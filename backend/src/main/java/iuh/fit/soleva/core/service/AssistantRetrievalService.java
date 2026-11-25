package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.AssistantProduct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class AssistantRetrievalService {
    private static final Logger log = LoggerFactory.getLogger(AssistantRetrievalService.class);
    private final ObjectProvider<VectorStore> stores;
    private final AssistantCatalogReader catalog;
    private final AssistantCatalogSyncService sync;

    public AssistantRetrievalService(ObjectProvider<VectorStore> stores, AssistantCatalogReader catalog, AssistantCatalogSyncService sync) {
        this.stores = stores;
        this.catalog = catalog;
        this.sync=sync;
    }

    public record Retrieval(String status, List<AssistantProduct> products) { }

    public Retrieval retrieve(String query) {
        return retrieve(query, AssistantSearchConstraints.parse(query), 4);
    }

    /** Outfit colors describe clothes; only explicit shoe requirements become SQL constraints. */
    public Retrieval retrieveOutfit(String query, AssistantSearchConstraints constraints) {
        return retrieve(query, constraints, 8);
    }

    private Retrieval retrieve(String query, AssistantSearchConstraints constraints, int limit) {
        var store = stores.getIfAvailable();
        if (store == null) return new Retrieval("DISABLED", List.of());
        try {
            var matches = store.similaritySearch(SearchRequest.builder().query(query).topK(30)
                    .similarityThreshold(0.35).build());
            var ids = matches.stream().map(d -> d.getMetadata().get("productId"))
                    .filter(Objects::nonNull).map(Object::toString).map(Long::valueOf).distinct().toList();
            var products = limit == 4 ? catalog.currentProducts(ids, constraints) : catalog.currentProducts(ids, constraints, limit);
            return new Retrieval(products.isEmpty() ? "NO_MATCH" : "MATCHED", products);
        } catch (RuntimeException exception) {
            // No prompts, credentials or raw upstream error bodies are written to logs.
            log.warn("Catalog retrieval unavailable ({})", exception.getClass().getSimpleName());
            return new Retrieval("UNAVAILABLE", List.of());
        }
    }

    public Map<String, Object> reindex() { return sync.refreshAll(); }
}
