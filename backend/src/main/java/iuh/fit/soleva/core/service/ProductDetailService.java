package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.ProductDetailDtos.*;
import iuh.fit.soleva.core.dto.CatalogAttributeDtos.*;
import iuh.fit.soleva.core.dto.ProductImageDtos.ImageView;
import iuh.fit.soleva.core.dto.ProductVariantDtos.VariantView;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.util.*;

@Service @RequiredArgsConstructor @Transactional(readOnly = true)
public class ProductDetailService {
    private final ProductService products;
    private final ProductVariantService variants;
    private final ProductImageService images;
    private final ProductReviewService reviews;
    private final iuh.fit.soleva.core.repository.VariantRepository variantRepository;

    public Detail detail(Long productId, Long colorId, Long sizeId) {
        var product = products.getById(productId, false);
        List<VariantView> options = variants.list(productId, false);
        if (sizeId != null && colorId == null) throw invalid("Cần chọn màu trước khi chọn size.");
        if (colorId != null && options.stream().noneMatch(v -> v.color().id().equals(colorId))) throw invalid("Màu không thuộc biến thể đang bán của sản phẩm.");
        Long selected = colorId != null ? colorId : options.stream().filter(VariantView::available).findFirst()
                .or(() -> options.stream().findFirst()).map(v -> v.color().id()).orElse(null);
        VariantView selectedVariant = sizeId == null ? null : options.stream()
                .filter(v -> v.color().id().equals(selected) && v.size().id().equals(sizeId))
                .findFirst().orElseThrow(() -> invalid("Sản phẩm không có tổ hợp màu-size này."));
        List<ColorView> colors = options.stream().map(VariantView::color).distinct().toList();
        List<SizeView> availableSizes = options.stream().filter(v -> v.color().id().equals(selected) && v.available())
                .map(VariantView::size).distinct().sorted(Comparator.comparingInt(SizeView::sortOrder).thenComparing(SizeView::id)).toList();
        var gallery = images.gallery(productId);
        ImageView primary = gallery.stream().filter(ImageView::primaryImage).findFirst().orElse(null);
        var selectedGallery = gallery.stream().filter(i -> i.colorId() == null || i.colorId().equals(selected)).toList();
        return new Detail(product, primary, selectedGallery, colors, options, selected, availableSizes, selectedVariant,
                selectedVariant != null && selectedVariant.available(), reviews.summary(productId));
    }

    public Detail detailBySlug(String slug, Long colorId, Long sizeId) {
        return detail(products.getBySlug(slug).id(), colorId, sizeId);
    }

    /** Nhựt Nam/Đức gọi bằng variantId, không dựng biến thể từ chuỗi màu/size.
     * Đây là báo giá hiện thời; service kho phải khóa/giữ/trừ lại tồn khi đặt đơn. */
    public VariantQuote quote(Long variantId, int quantity) {
        if (quantity < 1 || quantity > 10000) throw invalid("Số lượng phải từ 1 đến 10000.");
        VariantView variant = variants.resolvePurchasableVariant(variantId);
        if (!variant.available() || quantity > variant.availableQuantity()) {
            throw new CatalogException(409, "INSUFFICIENT_STOCK", "Số lượng vượt khả dụng hiện tại.");
        }
        Long productId = variantRepository.findProductId(variantId).orElseThrow(() -> invalid("Biến thể không tồn tại."));
        var product = products.getById(productId, false);
        var gallery = images.gallery(productId);
        String imageUrl = gallery.stream().filter(i -> Objects.equals(i.colorId(), variant.color().id())).findFirst()
                .or(() -> gallery.stream().filter(i -> i.colorId() == null && i.primaryImage()).findFirst())
                .or(() -> gallery.stream().filter(i -> i.colorId() == null).findFirst())
                .map(ImageView::url).orElse(null);
        return new VariantQuote(productId, variantId, variant.sku(), product.name(), variant.color().id(), variant.size().id(),
                quantity, variant.availableQuantity(), variant.unitPrice(), variant.unitPrice().multiply(BigDecimal.valueOf(quantity)), imageUrl);
    }

    private CatalogException invalid(String message) { return new CatalogException(400, "INVALID_SELECTION", message); }
}
