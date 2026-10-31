package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.repository.AssistantCatalogSyncRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;

@Service
public class AssistantCatalogSyncService {
    private static final Logger log=LoggerFactory.getLogger(AssistantCatalogSyncService.class);
    private final AssistantCatalogSyncRepository jobs;
    private final AssistantCatalogReader catalog;
    private final ObjectProvider<VectorStore> stores;
    private final TransactionTemplate tx;
    private final Environment environment;
    private Instant nextReconciliation=Instant.EPOCH;

    public AssistantCatalogSyncService(AssistantCatalogSyncRepository jobs, AssistantCatalogReader catalog,
            ObjectProvider<VectorStore> stores, TransactionTemplate tx, Environment environment) {
        this.jobs=jobs; this.catalog=catalog; this.stores=stores; this.tx=tx; this.environment=environment;
    }

    @Transactional
    public void changed(long productId) { jobs.enqueue(productId,false); }
    @Transactional
    public void categoryChanged(long categoryId) { jobs.enqueueCategory(categoryId); }

    @Transactional
    public Map<String,Object> refreshAll() {
        if (!enabled() || stores.getIfAvailable()==null) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Cần bật RAG và đồng bộ catalog tự động trước khi xếp hàng đồng bộ toàn bộ.");
        return Map.of("status","QUEUED","queuedProducts",jobs.enqueueAll(true));
    }

    public Map<String,Object> status() {
        var result=new LinkedHashMap<String,Object>();
        result.put("enabled",enabled() && stores.getIfAvailable()!=null);
        try { result.put("queueAvailable",true); result.put("queue",jobs.summary()); }
        catch (org.springframework.dao.DataAccessException error) {
            result.put("queueAvailable",false);
        }
        return result;
    }

    private boolean enabled() {
        return environment.getProperty("app.ai.rag.enabled",Boolean.class,false)
                && environment.getProperty("app.ai.catalog-sync.enabled",Boolean.class,true);
    }

    /** Runs on its own single-thread scheduler, not the mail/order scheduler or HTTP request. */
    public void poll() {
        if (!enabled()) return;
        var store=stores.getIfAvailable();
        if (store==null) return;
        try {
            if (!Instant.now().isBefore(nextReconciliation)) {
                tx.executeWithoutResult(s -> jobs.enqueueAll(false));
                nextReconciliation=Instant.now().plusSeconds(600);
            }
            for (int i=0;i<8 && !Thread.currentThread().isInterrupted();i++) {
                var claimed=tx.execute(s -> jobs.claim());
                if (claimed==null || claimed.isEmpty()) break;
                process(store,claimed.get());
            }
        } catch (RuntimeException error) {
            log.warn("Catalog sync queue unavailable ({})",error.getClass().getSimpleName());
        }
    }

    private void process(VectorStore store, AssistantCatalogSyncRepository.Job job) {
        try {
            // The reader's SQL transaction ends before calling Gemini/VectorStore.
            var document=catalog.document(job.productId());
            String hash=null;
            if (document.isEmpty()) store.delete(List.of(documentId(job.productId())));
            else {
                var product=document.get();
                String namespace=environment.getProperty("app.ai.vector.table","")+":"
                        +environment.getProperty("app.ai.embedding.model","")+":"
                        +environment.getProperty("app.ai.vector.dimensions","");
                hash=CheckoutPricingService.hash(namespace+":"+job.productId()+":"+product.text());
                if (job.forceRefresh() || !hash.equals(job.indexedHash()))
                    store.add(List.of(new Document(documentId(product.id()),product.text(),Map.of("productId",product.id()))));
            }
            jobs.complete(job,hash);
        } catch (RuntimeException error) {
            int delay=Math.min(900,15*(1<<Math.min(6,job.attempts())));
            String code=error.getClass().getSimpleName();
            jobs.retry(job,code.substring(0,Math.min(100,code.length())),delay);
            log.warn("Catalog sync will retry product {} ({})",job.productId(),code);
        }
    }

    public static String documentId(long productId) {
        return UUID.nameUUIDFromBytes(("soleva-product-"+productId).getBytes(StandardCharsets.UTF_8)).toString();
    }
}
