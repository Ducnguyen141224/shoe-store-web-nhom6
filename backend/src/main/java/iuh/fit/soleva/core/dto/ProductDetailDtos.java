package iuh.fit.soleva.core.dto;

import java.math.BigDecimal;
import java.util.List;
import iuh.fit.soleva.core.dto.CatalogAttributeDtos.*;
import iuh.fit.soleva.core.dto.ProductImageDtos.ImageView;
import iuh.fit.soleva.core.dto.ProductVariantDtos.VariantView;
import iuh.fit.soleva.core.dto.ReviewDtos.ReviewSummary;

public final class ProductDetailDtos {
    private ProductDetailDtos() {}
    public record Detail(ProductResponse product, ImageView primaryImage, List<ImageView> gallery,
                         List<ColorView> colors, List<VariantView> variants, Long selectedColorId,
                         List<SizeView> availableSizes, VariantView selectedVariant,
                         boolean canAddToCart, ReviewSummary reviews) {}
    public record VariantQuote(Long productId, Long variantId, String sku, String productName,
                               Long colorId, Long sizeId, int quantity, int availableQuantity,
                               BigDecimal unitPrice, BigDecimal totalPrice, String imageUrl) {}
}
