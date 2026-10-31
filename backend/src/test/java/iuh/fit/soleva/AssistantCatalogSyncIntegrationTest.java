package iuh.fit.soleva;

import iuh.fit.soleva.core.dto.*;
import iuh.fit.soleva.core.repository.*;
import iuh.fit.soleva.core.service.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Real JPA/JDBC transactions and queue claims, fake Gemini/vector calls. Only a disposable schema is accepted. */
@SpringBootTest(properties={"soleva.orders.scheduling=false","spring.flyway.enabled=false","app.ai.rag.enabled=false",
        "spring.ai.model.chat=none","spring.ai.model.embedding=none","spring.ai.model.image=none",
        "spring.ai.model.moderation=none","spring.ai.model.audio.speech=none","spring.ai.model.audio.transcription=none",
        "spring.datasource.hikari.connection-init-sql=SET time_zone = '+00:00'","spring.jpa.properties.hibernate.jdbc.time_zone=UTC"})
@EnabledIfSystemProperty(named="soleva.test.url",matches="jdbc:mariadb:.*soleva_catalog_sync_test_[a-f0-9]{10}")
class AssistantCatalogSyncIntegrationTest {
    @MockitoBean org.springframework.ai.chat.model.ChatModel chatModel;
    @MockitoBean(name="aiHttpClientCustomizer") org.springframework.boot.web.client.RestClientCustomizer httpCustomizer;
    @MockitoBean VectorStore vector;
    @Autowired AssistantCatalogSyncRepository jobs;
    @Autowired AssistantCatalogReader reader;
    @Autowired AssistantCatalogSyncService queue;
    @Autowired ProductService products;
    @Autowired CategoryService categories;
    @Autowired ApplicationContext context;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;
    AssistantCatalogSyncService worker;
    MockEnvironment environment;
    long id;

    @DynamicPropertySource static void database(DynamicPropertyRegistry registry) {
        OrderWorkflowIntegrationTest.database(registry);
    }

    @BeforeEach void fixture() {
        reset(vector);
        jdbc.update("DELETE FROM assistant_catalog_sync_jobs");
        id=Objects.requireNonNull(jdbc.queryForObject("SELECT MIN(id) FROM products",Long.class));
        jdbc.update("UPDATE products SET lifecycle_status='INACTIVE'");
        jdbc.update("UPDATE categories SET active=TRUE");
        jdbc.update("UPDATE products SET name='Sync fixture',description='Giay di hoc',material='Mesh',gender='UNISEX',price=1000000,compare_at_price=NULL,lifecycle_status='ACTIVE' WHERE id=?",id);
        environment=new MockEnvironment().withProperty("app.ai.rag.enabled","true")
                .withProperty("app.ai.catalog-sync.enabled","true").withProperty("app.ai.vector.table","test_vectors")
                .withProperty("app.ai.embedding.model","test-embedding").withProperty("app.ai.vector.dimensions","3");
        worker=newWorker();
        // Bootstrap all imported products without pressing the admin button; then isolate incremental work.
        for (int i=0;i<10;i++) worker.poll();
        assertThat(jobs.summary().pending()).isZero();
        verify(vector).add(argThat((List<Document> docs) -> docs.getFirst().getId().equals(AssistantCatalogSyncService.documentId(id))));
        clearInvocations(vector);
    }

    AssistantCatalogSyncService newWorker() {
        return new AssistantCatalogSyncService(jobs,reader,context.getBeanProvider(VectorStore.class),tx,environment);
    }
    ProductResponse product() { return products.getById(id,true); }
    ProductRequest request(String name,BigDecimal price) {
        var p=product();
        return new ProductRequest(p.category().id(),p.code(),name,p.slug(),p.description(),p.material(),p.gender(),price,null,p.version());
    }

    @Test void committedChangeEmbedsOutsideTransactionAndUsesStableDocumentId() {
        doAnswer(call -> { assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse(); return null; })
                .when(vector).add(anyList());
        products.update(id,request("Giày phiên bản mới",product().price()));
        verify(vector,never()).add(anyList());
        assertThat(jobs.summary().pending()).isEqualTo(1);
        worker.poll();
        verify(vector).add(argThat((List<Document> docs) -> docs.getFirst().getText().contains("Giày phiên bản mới")
                && docs.getFirst().getId().equals(AssistantCatalogSyncService.documentId(id))));
        assertThat(jobs.summary().pending()).isZero();
    }

    @Test void priceAndStockChangesDoNotSpendEmbeddingQuota() {
        products.update(id,request(product().name(),new BigDecimal("1200000")));
        jdbc.update("UPDATE product_variants SET stock_quantity=3 WHERE product_id=?",id);
        assertThat(jobs.summary().pending()).isZero();
        worker.poll(); verifyNoInteractions(vector);
    }

    @Test void rollbackDoesNotPublishWorkAndWorkerCannotSeeUncommittedChange() {
        String original=product().name();
        tx.executeWithoutResult(status -> {
            products.update(id,request("Không được commit",product().price()));
            try (var executor=Executors.newSingleThreadExecutor()) {
                executor.submit(worker::poll).get(10,TimeUnit.SECONDS);
            } catch (Exception error) { throw new IllegalStateException(error); }
            verifyNoInteractions(vector);
            status.setRollbackOnly();
        });
        assertThat(product().name()).isEqualTo(original);
        assertThat(jobs.summary().pending()).isZero();
    }

    @Test void hiddenProductIsDeletedFromIndexAndPublishAddsItBack() {
        products.changeStatus(id,new ProductStatusRequest(iuh.fit.soleva.core.entity.Product.LifecycleStatus.INACTIVE,product().version()));
        worker.poll();
        verify(vector).delete(List.of(AssistantCatalogSyncService.documentId(id)));
        products.publish(id,product().version()); worker.poll();
        verify(vector).add(anyList());
    }

    @Test void deletedProductStillHasADurableRemovalJob() {
        products.delete(id,product().version());
        assertThat(jobs.summary().pending()).isEqualTo(1);
        worker.poll();
        verify(vector).delete(List.of(AssistantCatalogSyncService.documentId(id)));
        assertThat(jobs.summary().pending()).isZero();
    }

    @Test void categoryRenameAndHideReconcileAffectedProducts() {
        var c=product().category();
        categories.update(c.id(),new CategoryRequest(c.code(),"Danh mục mới",c.slug(),c.description(),true));
        for(int i=0;i<5;i++)worker.poll();
        verify(vector).add(argThat((List<Document> docs) -> docs.getFirst().getText().contains("Danh mục mới")));
        clearInvocations(vector);
        categories.changeStatus(c.id(),false);
        for(int i=0;i<5;i++)worker.poll();
        verify(vector).delete(List.of(AssistantCatalogSyncService.documentId(id)));
        verify(vector,never()).add(anyList());
    }

    @Test void providerFailureDoesNotUndoProductAndBackoffSurvivesWorkerRestart() {
        doThrow(new IllegalStateException("private upstream response must not be stored")).when(vector).add(anyList());
        products.update(id,request("Đã lưu dù Gemini lỗi",product().price()));
        worker.poll();
        assertThat(product().name()).isEqualTo("Đã lưu dù Gemini lỗi");
        assertThat(jobs.summary().retrying()).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT last_error_code FROM assistant_catalog_sync_jobs WHERE product_id=?",String.class,id))
                .isEqualTo("IllegalStateException");
        clearInvocations(vector);
        worker=newWorker(); worker.poll();
        verify(vector,never()).add(anyList()); // Startup must not bypass the saved retry deadline.
        assertThat(jobs.summary().retrying()).isEqualTo(1);
        doNothing().when(vector).add(anyList());
        jdbc.update("UPDATE assistant_catalog_sync_jobs SET next_attempt_at=UTC_TIMESTAMP(6) WHERE product_id=?",id);
        worker.poll(); verify(vector).add(anyList());
        assertThat(jobs.summary().pending()).isZero();
    }

    @Test void updateDuringEmbeddingCannotBeLostByCompletingTheOlderJob() {
        var edited=new AtomicBoolean();
        doAnswer(call -> {
            if (edited.compareAndSet(false,true)) products.update(id,request("Nội dung cuối cùng",product().price()));
            return null;
        }).when(vector).add(anyList());
        products.update(id,request("Nội dung đang embed",product().price()));
        worker.poll();
        verify(vector,times(2)).add(anyList());
        verify(vector).add(argThat((List<Document> docs) -> docs.getFirst().getText().contains("Nội dung cuối cùng")));
        assertThat(jobs.summary().pending()).isZero();
    }

    @Test void unchangedRestartSkipsEmbeddingsButManualRefreshForcesRepair() {
        worker=newWorker(); worker.poll();
        verify(vector,never()).add(anyList());
        clearInvocations(vector);
        assertThat(worker.refreshAll().get("status")).isEqualTo("QUEUED");
        for(int i=0;i<10;i++)worker.poll();
        verify(vector).add(anyList());
        assertThat(jobs.summary().pending()).isZero();
    }
}
