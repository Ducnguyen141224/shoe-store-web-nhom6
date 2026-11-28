package iuh.fit.soleva.core.service;

import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.ObjectProvider;
import java.util.List;
import java.util.Map;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class AssistantRetrievalServiceTest {
    @SuppressWarnings("unchecked")
    private final ObjectProvider<VectorStore> stores = mock(ObjectProvider.class);
    private final AssistantCatalogReader catalog = mock(AssistantCatalogReader.class);
    private final AssistantCatalogSyncService sync = mock(AssistantCatalogSyncService.class);

    @Test void disabledRagDoesNotCallEmbeddingOrDatabase() {
        var result = new AssistantRetrievalService(stores, catalog,sync).retrieve("giày đi học");
        assertThat(result.status()).isEqualTo("DISABLED");
        verifyNoInteractions(catalog);
    }
    @Test void vectorResultsAreRecheckedAgainstLiveCatalog() {
        var store = mock(VectorStore.class);
        when(stores.getIfAvailable()).thenReturn(store);
        when(store.similaritySearch(any(SearchRequest.class))).thenReturn(List.of(
                new Document("old index", Map.of("productId", 1L)),
                new Document("hidden product", Map.of("productId", 2L))));
        when(catalog.currentProducts(eq(List.of(1L, 2L)), any())).thenReturn(List.of());
        var result = new AssistantRetrievalService(stores, catalog,sync).retrieve("size 42 dưới 1 triệu");
        assertThat(result.status()).isEqualTo("NO_MATCH");
        assertThat(result.products()).isEmpty();
        verify(catalog).currentProducts(eq(List.of(1L, 2L)), any());
    }
    @Test void embeddingFailureIsNotReportedAsNoStock() {
        var store = mock(VectorStore.class);
        when(stores.getIfAvailable()).thenReturn(store);
        when(store.similaritySearch(any(SearchRequest.class))).thenThrow(new IllegalStateException("offline"));
        assertThat(new AssistantRetrievalService(stores, catalog,sync).retrieve("giày").status()).isEqualTo("UNAVAILABLE");
    }

    @Test void visualQueryDoesNotOverrideExplicitCustomerConstraints() {
        var store = mock(VectorStore.class);
        when(stores.getIfAvailable()).thenReturn(store);
        when(store.similaritySearch(any(SearchRequest.class))).thenReturn(List.of(new Document("shoe", Map.of("productId", 1L))));
        when(catalog.currentProducts(anyList(), any())).thenReturn(List.of());
        var constraints = AssistantSearchConstraints.parse("size 42 dưới 1 triệu");
        new AssistantRetrievalService(stores, catalog, sync).retrieve("Giày nữ size 35 dưới 10 nghìn", constraints);
        verify(catalog).currentProducts(List.of(1L), constraints);
    }

    @Test void closestImageSearchPrioritizesMatchingTypeAndColorOverGenericVectorOrder() {
        var store = mock(VectorStore.class);
        when(stores.getIfAvailable()).thenReturn(store);
        when(store.similaritySearch(any(SearchRequest.class))).thenReturn(List.of(
                new Document("slipper", Map.of("productId", 1L)),
                new Document("black sneaker", Map.of("productId", 2L)),
                new Document("pink sneaker", Map.of("productId", 3L))));

        var slipper = new AssistantCatalogReader.SearchCandidate(
                new iuh.fit.soleva.core.dto.AssistantProduct(1L, "Dép quai ngang", "dep-1", java.math.BigDecimal.TEN,
                        List.of(new iuh.fit.soleva.core.dto.AssistantProduct.AvailableVariant("Hồng", "39", 4))),
                "Dép Thông Dụng", "EVA", "Dép nhẹ", iuh.fit.soleva.core.entity.Product.Gender.FEMALE);
        var blackSneaker = new AssistantCatalogReader.SearchCandidate(
                new iuh.fit.soleva.core.dto.AssistantProduct(2L, "Giày Thể Thao Core", "sneaker-den", java.math.BigDecimal.TEN,
                        List.of(new iuh.fit.soleva.core.dto.AssistantProduct.AvailableVariant("Đen", "39", 4))),
                "Giày Thể Thao", "Mesh", "Sneaker êm chân", iuh.fit.soleva.core.entity.Product.Gender.UNISEX);
        var pinkSneaker = new AssistantCatalogReader.SearchCandidate(
                new iuh.fit.soleva.core.dto.AssistantProduct(3L, "Giày Thể Thao Aura", "sneaker-hong", java.math.BigDecimal.TEN,
                        List.of(new iuh.fit.soleva.core.dto.AssistantProduct.AvailableVariant("Trắng", "39", 2),
                                new iuh.fit.soleva.core.dto.AssistantProduct.AvailableVariant("Hồng", "39", 5))),
                "Giày Thể Thao", "Mesh", "Sneaker cổ thấp", iuh.fit.soleva.core.entity.Product.Gender.FEMALE);

        when(catalog.searchCandidates(any())).thenReturn(List.of(slipper, blackSneaker, pinkSneaker));
        var hints = AssistantRetrievalService.VisualSearchHints.from(
                "Sneaker thể thao cổ thấp màu hồng phối trắng", "the thao", "hong", "trang");

        var result = new AssistantRetrievalService(stores, catalog, sync)
                .retrieveClosestForImage("Tìm giày tương tự", AssistantSearchConstraints.parse(""), hints, Map.of());
        assertThat(result.status()).isEqualTo("MATCHED");
        assertThat(result.products().getFirst().id()).isEqualTo(3L);
        assertThat(result.products().getFirst().variants().getFirst().color()).isEqualTo("Hồng");
        assertThat(result.products()).extracting(iuh.fit.soleva.core.dto.AssistantProduct::id).doesNotContain(1L);
    }
}
