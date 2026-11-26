package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.AssistantProduct;
import iuh.fit.soleva.core.entity.*;
import iuh.fit.soleva.core.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.ObjectProvider;
import java.math.BigDecimal;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AssistantTrackedRankingTest {
    private final ProductRepository products = mock(ProductRepository.class);
    private final VariantRepository variants = mock(VariantRepository.class);
    private final PromotionRepository promotions = mock(PromotionRepository.class);
    private final AssistantCatalogReader catalog = new AssistantCatalogReader(products, variants,
            new PromotionService(promotions, products, java.time.Clock.systemUTC()));
    @SuppressWarnings("unchecked")
    private final ObjectProvider<VectorStore> stores = mock(ObjectProvider.class);
    private final VectorStore vector = mock(VectorStore.class);
    private final AssistantRetrievalService retrieval = new AssistantRetrievalService(
            stores, catalog, mock(AssistantCatalogSyncService.class));
    private final List<Product> productRows = new ArrayList<>();
    private final List<ProductVariant> variantRows = new ArrayList<>();

    private Product product(long id, int price, String category, String size, String color, int stock) {
        var c = new Category(); c.setName(category); c.setActive(true);
        var p = new Product(); p.setId(id); p.setName("Shoe " + id); p.setSlug("shoe-" + id);
        p.setCategory(c); p.setPrice(BigDecimal.valueOf(price)); p.setGender(Product.Gender.UNISEX);
        p.setLifecycleStatus(Product.LifecycleStatus.ACTIVE); productRows.add(p);
        variant(p, size, color, stock);
        return p;
    }

    private void variant(Product product, String size, String color, int stock) {
        var c = new Color(); c.setName(color); c.setActive(true);
        var s = new ShoeSize(); s.setLabel(size); s.setActive(true);
        var v = new ProductVariant(); v.setProduct(product); v.setColor(c); v.setSize(s);
        v.setActive(true); v.setStockInitialized(true); v.setStockQuantity(stock); variantRows.add(v);
    }

    private void database() {
        when(products.findAllById(anyList())).thenAnswer(call -> {
            List<Long> ids = call.getArgument(0);
            // Deliberately use a different database order than the tracking order.
            return productRows.stream().filter(p -> ids.contains(p.getId())).sorted(
                    Comparator.comparing(Product::getId).reversed()).toList();
        });
        when(variants.findForAssistant(anyList())).thenAnswer(call -> {
            List<Long> ids = call.getArgument(0);
            return variantRows.stream().filter(v -> ids.contains(v.getProduct().getId())).toList();
        });
    }

    private AssistantRetrievalService.Retrieval search(String query, Long... ids) {
        return retrieval.retrieve(query, List.of(ids), AssistantSearchConstraints.parse(query));
    }

    @Test void recommendationsAndComparisonUseTheSamePromotionalPrice() {
        product(1, 1200000, "Sneaker", "40", "Đen", 3);
        database();
        var promotion = new Promotion();
        promotion.discountType = "PERCENT";
        promotion.discountValue = new BigDecimal("20");
        when(promotions.applicable(eq(1L), any())).thenReturn(List.of(promotion));
        var results = catalog.currentProducts(List.of(1L), AssistantSearchConstraints.parse("giày size 40 dưới 1 triệu"));
        assertThat(results).hasSize(1);
        assertThat(results.getFirst().price()).isEqualByComparingTo("960000");
        assertThat(catalog.comparisonProducts(List.of(1L)).getFirst().price()).isEqualByComparingTo("960000");
    }

    @Test void unavailableAIsSkippedAndBThenCAreReturnedInTrackingOrder() {
        product(1, 800000, "Sneaker", "40", "Đen", 0);
        product(2, 900000, "Sneaker", "40", "Đen", 2);
        product(3, 700000, "Sneaker", "40", "Đen", 5);
        database();
        assertThat(search("Gợi ý đôi phù hợp với tôi", 1L, 2L, 3L).products())
                .extracting(AssistantProduct::id).containsExactly(2L, 3L);
    }

    @Test void strictBudgetAndExactAvailableVariantWinOverTrackingScores() {
        product(1, 1200000, "Sneaker", "40", "Đen", 5);
        product(2, 890000, "Sneaker", "40", "Đen", 0);
        product(3, 790000, "Sneaker", "40", "Đen", 4);
        product(4, 1000000, "Sneaker", "40", "Đen", 5);
        product(5, 750000, "Sneaker", "41", "Đen", 5);
        database();
        var result = search("Giày size 40 giá dưới 1tr", 1L, 2L, 3L, 4L, 5L);
        assertThat(result.products()).extracting(AssistantProduct::id).containsExactly(3L);
        assertThat(result.products().getFirst().variants()).allMatch(v -> v.size().equals("40") && v.quantity() > 0);
    }

    @Test void vectorOnlyFillsRemainingSlotsWithoutDuplicatesOrMovingTrackedProducts() {
        product(1, 800000, "Sneaker", "40", "Đen", 0);
        product(2, 890000, "Sneaker", "40", "Đen", 3);
        product(3, 790000, "Sneaker", "40", "Đen", 2);
        product(4, 950000, "Sneaker", "40", "Đen", 8);
        product(5, 990000, "Sneaker", "40", "Đen", 1);
        database(); when(stores.getIfAvailable()).thenReturn(vector);
        when(vector.similaritySearch(any(SearchRequest.class))).thenReturn(List.of(
                new Document("extra", Map.of("productId", 4L)),
                new Document("tracked", Map.of("productId", 2L)),
                new Document("extra", Map.of("productId", 5L))));
        assertThat(search("Giày size 40 giá dưới 1tr", 1L, 2L, 3L).products())
                .extracting(AssistantProduct::id).containsExactly(2L, 3L, 4L, 5L);
    }

    @Test void fourValidTrackedProductsDoNotNeedAnEmbeddingCall() {
        for (long id = 1; id <= 5; id++) product(id, 800000, "Sneaker", "40", "Đen", 2);
        database();
        assertThat(search("Gợi ý theo sở thích", 5L, 2L, 4L, 1L, 3L).products())
                .extracting(AssistantProduct::id).containsExactly(5L, 2L, 4L, 1L);
        verifyNoInteractions(vector);
    }

    @Test void hiddenProductsAndInactiveCategoriesAndVariantsAreSkipped() {
        product(1, 800000, "Sneaker", "40", "Đen", 2).setLifecycleStatus(Product.LifecycleStatus.INACTIVE);
        product(2, 800000, "Sneaker", "40", "Đen", 2).getCategory().setActive(false);
        product(3, 800000, "Sneaker", "40", "Đen", 2); variantRows.getLast().setActive(false);
        product(4, 800000, "Sneaker", "40", "Đen", 2); variantRows.getLast().setStockInitialized(false);
        product(5, 800000, "Sneaker", "40", "Đen", 2);
        database();
        assertThat(search("Gợi ý", 1L, 2L, 3L, 4L, 5L).products())
                .extracting(AssistantProduct::id).containsExactly(5L);
    }

    @Test void colorAndSizeMustBelongToTheSameVariant() {
        var p = product(1, 800000, "Sneaker", "40", "Trắng", 3);
        variant(p, "41", "Đen", 4);
        product(2, 800000, "Sneaker", "40", "Đen", 3);
        database();
        assertThat(search("Giày màu đen size 40", 1L, 2L).products())
                .extracting(AssistantProduct::id).containsExactly(2L);
    }

    @Test void sandalsRequestDoesNotReturnTrackedRunningShoes() {
        product(1, 400000, "Giày chạy bộ", "40", "Đen", 5);
        product(2, 450000, "Sandal", "40", "Đen", 5);
        database();
        assertThat(search("Sandal dưới 500k", 1L, 2L).products())
                .extracting(AssistantProduct::id).containsExactly(2L);
    }

    @Test void embeddingFailureStillReturnsValidatedTrackingResults() {
        product(1, 800000, "Sneaker", "40", "Đen", 2); database();
        when(stores.getIfAvailable()).thenReturn(vector);
        when(vector.similaritySearch(any(SearchRequest.class))).thenThrow(new IllegalStateException("offline"));
        var result = search("Gợi ý", 1L);
        assertThat(result.status()).isEqualTo("MATCHED");
        assertThat(result.products()).extracting(AssistantProduct::id).containsExactly(1L);
    }
    @Test void specificPurposeFiltersSemanticCandidatesBeforeTrackingPriority() {
        product(1, 800000, "Sneaker", "40", "Đen", 2);
        product(2, 800000, "Sneaker", "40", "Đen", 2);
        product(3, 800000, "Sneaker", "40", "Đen", 2);
        database(); when(stores.getIfAvailable()).thenReturn(vector);
        when(vector.similaritySearch(any(SearchRequest.class))).thenReturn(List.of(
                new Document("school", Map.of("productId", 3L)),
                new Document("school", Map.of("productId", 2L))));
        assertThat(search("Tìm giày đi học size 40 dưới 1tr", 1L, 2L, 3L).products())
                .extracting(AssistantProduct::id).containsExactly(2L, 3L);
        verify(vector, times(1)).similaritySearch(any(SearchRequest.class));
    }
}
