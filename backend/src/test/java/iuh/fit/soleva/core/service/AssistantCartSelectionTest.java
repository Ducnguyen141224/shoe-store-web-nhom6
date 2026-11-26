package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.repository.*;
import iuh.fit.soleva.core.entity.*;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class AssistantCartSelectionTest {
    private final ProductRepository products = mock(ProductRepository.class);
    private final VariantRepository variants = mock(VariantRepository.class);
    private final AssistantCatalogReader reader = new AssistantCatalogReader(products,variants,
            new PromotionService(mock(PromotionRepository.class), products, java.time.Clock.systemUTC()));

    private void setup(int stock) {
        var category = new Category(); category.setActive(true);
        var product = new Product(); product.setId(5L); product.setCategory(category);
        product.setLifecycleStatus(Product.LifecycleStatus.ACTIVE); product.setPrice(new BigDecimal("900000"));
        product.setName("Sneaker");
        var color = new Color(); color.setName("Đen"); color.setActive(true);
        var size = new ShoeSize(); size.setLabel("42"); size.setActive(true);
        var variant = new ProductVariant(); variant.setId(17L); variant.setProduct(product); variant.setColor(color);
        variant.setSize(size); variant.setActive(true); variant.setStockInitialized(true); variant.setStockQuantity(stock);
        when(products.findById(5L)).thenReturn(Optional.of(product));
        when(variants.findByProductIdOrderById(5L)).thenReturn(List.of(variant));
    }
    @Test void selectsExactSizeAndColorFromDatabase() {
        setup(3);
        assertThat(reader.prepareCart(5L,"den","42",2).variantId()).isEqualTo(17L);
    }
    @Test void missingSizeDoesNotSelectAnotherSize() {
        setup(3);
        assertThatThrownBy(() -> reader.prepareCart(5L,"Đen","41",1)).isInstanceOf(IllegalArgumentException.class);
    }
    @Test void stockAndQuantityAreEnforced() {
        setup(1);
        assertThatThrownBy(() -> reader.prepareCart(5L,"Đen","42",2)).hasMessageContaining("không đủ hàng");
        assertThatThrownBy(() -> reader.prepareCart(5L,"Đen","42",0)).isInstanceOf(IllegalArgumentException.class);
    }
}
