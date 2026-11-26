package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.AssistantComparison;
import iuh.fit.soleva.core.dto.AssistantProduct;
import iuh.fit.soleva.core.entity.*;
import iuh.fit.soleva.core.repository.ProductRepository;
import iuh.fit.soleva.core.repository.VariantRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class AssistantComparisonCatalogTest {
    @Test void usesCurrentPublicFactsPreservesChosenOrderAndDoesNotAdvertiseUnavailableVariants() {
        var products = mock(ProductRepository.class);
        var variants = mock(VariantRepository.class);
        var reader = new AssistantCatalogReader(products, variants,
                new PromotionService(mock(iuh.fit.soleva.core.repository.PromotionRepository.class), products, java.time.Clock.systemUTC()));
        var category = new Category(); category.setActive(true); category.setName("Sneaker");
        var first = product(1, category);
        var second = product(2, category);
        var hidden = product(3, category);
        hidden.setLifecycleStatus(Product.LifecycleStatus.INACTIVE);
        var ids = List.of(2L, 1L, 3L);
        when(products.findAllById(ids)).thenReturn(List.of(first, second, hidden));
        var valid = variant(first); valid.setStockQuantity(4);
        var uninitialized = variant(first); uninitialized.setStockInitialized(false);
        var unavailableColor = variant(second); unavailableColor.getColor().setActive(false);
        var unavailableSize = variant(second); unavailableSize.getSize().setActive(false);
        var soldOut = variant(second); soldOut.setStockQuantity(0);
        var inactive = variant(second); inactive.setActive(false);
        when(variants.findForAssistant(ids)).thenReturn(List.of(valid, uninitialized, unavailableColor, unavailableSize, soldOut, inactive));

        var result = reader.comparisonProducts(ids);
        assertThat(result).extracting(AssistantComparison.Product::id).containsExactly(2L, 1L);
        assertThat(result.getFirst().variants()).isEmpty();
        assertThat(result.getLast().variants()).containsExactly(new AssistantProduct.AvailableVariant("Trắng", "39", 4));
        assertThat(result.getLast().material()).isEqualTo("Canvas");
        assertThat(result.getLast().price()).isEqualByComparingTo("790000");
    }

    private Product product(long id, Category category) {
        var p = new Product(); p.setId(id); p.setCategory(category); p.setName("Mẫu " + id);
        p.setSlug("mau-" + id); p.setMaterial("Canvas"); p.setPrice(new BigDecimal("790000"));
        p.setLifecycleStatus(Product.LifecycleStatus.ACTIVE); p.setGender(Product.Gender.UNISEX);
        return p;
    }

    private ProductVariant variant(Product product) {
        var color = new Color(); color.setName("Trắng"); color.setActive(true);
        var size = new ShoeSize(); size.setLabel("39"); size.setActive(true);
        var variant = new ProductVariant(); variant.setProduct(product); variant.setColor(color); variant.setSize(size);
        variant.setActive(true); variant.setStockInitialized(true); variant.setStockQuantity(2);
        return variant;
    }
}
