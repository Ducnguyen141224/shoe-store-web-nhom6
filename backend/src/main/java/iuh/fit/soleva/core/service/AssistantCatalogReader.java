package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.AssistantProduct;
import iuh.fit.soleva.core.entity.Product;
import iuh.fit.soleva.core.repository.ProductRepository;
import iuh.fit.soleva.core.repository.VariantRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class AssistantCatalogReader {
    private final ProductRepository products;
    private final VariantRepository variants;
    private final PromotionService promotions;

    public AssistantCatalogReader(ProductRepository products, VariantRepository variants, PromotionService promotions) {
        this.products = products;
        this.variants = variants;
        this.promotions = promotions;
    }

    public record CatalogText(Long id, String text) { }

    @Transactional(readOnly = true)
    public List<CatalogText> documents() {
        return products.findAll().stream().filter(this::visible).map(this::text).toList();
    }

    @Transactional(readOnly = true)
    public Optional<CatalogText> document(long productId) {
        return products.findById(productId).filter(this::visible).map(this::text);
    }

    private CatalogText text(Product p) {
        return new CatalogText(p.getId(),String.join("\n", "Sản phẩm: " + p.getName(),
                "Danh mục: " + p.getCategory().getName(), "Giới tính: " + gender(p),
                "Chất liệu: " + Objects.toString(p.getMaterial(), ""),
                "Mô tả: " + Objects.toString(p.getDescription(), "")));
    }

    @Transactional(readOnly = true)
    public List<AssistantProduct> currentProducts(List<Long> ids, AssistantSearchConstraints constraints) {
        if (ids.isEmpty()) return List.of();
        var byProduct = variants.findForAssistant(ids).stream()
                .filter(v -> v.isActive() && v.isStockInitialized() && v.getStockQuantity() > 0
                        && v.getColor().isActive() && v.getSize().isActive())
                .filter(v -> constraints.matchesVariant(v.getColor().getName(), v.getSize().getLabel()))
                .collect(java.util.stream.Collectors.groupingBy(v -> v.getProduct().getId()));
        var current = new HashMap<Long, AssistantProduct>();
        products.findAllById(ids).stream().filter(this::visible)
                .filter(p -> p.getPrice() != null && constraints.matchesProduct(promotions.price(p.getId(), p.getPrice()), p.getGender()))
                .forEach(p -> {
                    var available = byProduct.getOrDefault(p.getId(), List.of()).stream()
                            .map(v -> new AssistantProduct.AvailableVariant(v.getColor().getName(),
                                    v.getSize().getLabel(), v.getStockQuantity())).toList();
                    if (!available.isEmpty()) current.put(p.getId(), new AssistantProduct(p.getId(),
                            p.getName(), p.getSlug(), promotions.price(p.getId(), p.getPrice()), available));
                });
        return ids.stream().map(current::get).filter(Objects::nonNull).limit(4).toList();
    }

    private boolean visible(Product product) {
        return product.getLifecycleStatus() == Product.LifecycleStatus.ACTIVE && product.getCategory().isActive();
    }

    @Transactional(readOnly = true)
    public iuh.fit.soleva.core.dto.AssistantCartProposal prepareCart(long productId, String color, String size, int quantity) {
        if (quantity < 1 || quantity > 10) throw new IllegalArgumentException("Số lượng cần từ 1 đến 10 đôi.");
        var product = products.findById(productId).filter(this::visible)
                .orElseThrow(() -> new IllegalArgumentException("Sản phẩm không còn được bán."));
        if (product.getPrice() == null) throw new IllegalArgumentException("Sản phẩm chưa có giá bán.");
        var matches = variants.findByProductIdOrderById(productId).stream()
                .filter(v -> v.isActive() && v.isStockInitialized() && v.getColor().isActive() && v.getSize().isActive())
                .filter(v -> AssistantSearchConstraints.normalize(v.getColor().getName()).equals(AssistantSearchConstraints.normalize(color)))
                .filter(v -> v.getSize().getLabel().equalsIgnoreCase(size)).toList();
        if (matches.size() != 1) throw new IllegalArgumentException("Chưa xác định đúng màu và size. Hãy hỏi lại khách.");
        var variant = matches.getFirst();
        if (variant.getStockQuantity() < quantity) throw new IllegalArgumentException("Biến thể không đủ hàng cho số lượng yêu cầu.");
        return new iuh.fit.soleva.core.dto.AssistantCartProposal(productId, variant.getId(), product.getName(),
                variant.getColor().getName(), variant.getSize().getLabel(), quantity, promotions.price(productId, product.getPrice()));
    }

    private String gender(Product product) {
        return switch (product.getGender() == null ? Product.Gender.UNISEX : product.getGender()) {
            case MALE -> "Nam";
            case FEMALE -> "Nữ";
            case UNISEX -> "Unisex";
        };
    }
}
