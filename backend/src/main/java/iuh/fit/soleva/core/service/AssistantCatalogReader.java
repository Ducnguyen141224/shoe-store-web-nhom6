package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.AssistantProduct;
import iuh.fit.soleva.core.dto.AssistantComparison;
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
    public record SearchCandidate(
            AssistantProduct product,
            String categoryName,
            String material,
            String description,
            Product.Gender gender
    ) { }

    @Transactional(readOnly = true)
    public List<CatalogText> documents() {
        var visible = products.findAll().stream().filter(this::visible).toList();
        if (visible.isEmpty()) return List.of();
        var colorsByProduct = activeColorsByProduct(visible.stream().map(Product::getId).toList());
        return visible.stream().map(p -> text(p, colorsByProduct.getOrDefault(p.getId(), Set.of()))).toList();
    }

    @Transactional(readOnly = true)
    public Optional<CatalogText> document(long productId) {
        return products.findById(productId).filter(this::visible)
                .map(p -> text(p, activeColorsByProduct(List.of(productId)).getOrDefault(productId, Set.of())));
    }

    private Map<Long, Set<String>> activeColorsByProduct(Collection<Long> productIds) {
        if (productIds.isEmpty()) return Map.of();
        var colors = new HashMap<Long, Set<String>>();
        variants.findForAssistant(productIds).stream()
                .filter(v -> v.isActive() && v.getColor() != null && v.getColor().isActive()
                        && v.getColor().getName() != null && !v.getColor().getName().isBlank())
                .forEach(v -> colors.computeIfAbsent(v.getProduct().getId(), ignored -> new LinkedHashSet<>())
                        .add(v.getColor().getName().trim()));
        return colors;
    }

    private CatalogText text(Product p, Collection<String> colors) {
        var lines = new ArrayList<String>();
        lines.add("Sản phẩm: " + p.getName());
        lines.add("Danh mục: " + p.getCategory().getName());
        lines.add("Giới tính: " + gender(p));
        if (!colors.isEmpty()) lines.add("Màu sắc: " + String.join(", ", colors));
        lines.add("Chất liệu: " + Objects.toString(p.getMaterial(), ""));
        lines.add("Mô tả: " + Objects.toString(p.getDescription(), ""));
        return new CatalogText(p.getId(), String.join("\n", lines));
    }

    @Transactional(readOnly = true)
    public List<AssistantProduct> currentProducts(List<Long> ids, AssistantSearchConstraints constraints) {
        return currentProducts(ids, constraints, 4);
    }

    @Transactional(readOnly = true)
    public List<AssistantProduct> currentProducts(List<Long> ids, AssistantSearchConstraints constraints, int limit) {
        if (ids.isEmpty()) return List.of();
        var byProduct = variants.findForAssistant(ids).stream()
                .filter(v -> v.isActive() && v.isStockInitialized() && v.getStockQuantity() > 0
                        && v.getColor().isActive() && v.getSize().isActive())
                .filter(v -> constraints.matchesVariant(v.getColor().getName(), v.getSize().getLabel()))
                .collect(java.util.stream.Collectors.groupingBy(v -> v.getProduct().getId()));
        var current = new HashMap<Long, AssistantProduct>();
        products.findAllById(ids).stream().filter(this::visible)
                .filter(constraints::matchesType)
                .filter(p -> p.getPrice() != null && constraints.matchesProduct(promotions.price(p.getId(), p.getPrice()), p.getGender()))
                .forEach(p -> {
                    var available = byProduct.getOrDefault(p.getId(), List.of()).stream()
                            .map(v -> new AssistantProduct.AvailableVariant(v.getColor().getName(),
                                    v.getSize().getLabel(), v.getStockQuantity())).toList();
                    if (!available.isEmpty()) current.put(p.getId(), new AssistantProduct(p.getId(),
                            p.getName(), p.getSlug(), promotions.price(p.getId(), p.getPrice()), available));
                });
        return ids.stream().map(current::get).filter(Objects::nonNull).limit(Math.clamp(limit, 1, 8)).toList();
    }

    @Transactional(readOnly = true)
    public List<AssistantProduct> currentProductsPrioritizingColor(List<Long> ids, AssistantSearchConstraints constraints,
                                                                   String preferredColor, int limit) {
        return currentProducts(ids, constraints, limit).stream()
                .map(p -> prioritizeColor(p, preferredColor))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<SearchCandidate> searchCandidates(AssistantSearchConstraints constraints) {
        var visible = products.findAllVisible();
        if (visible.isEmpty()) return List.of();
        var ids = visible.stream().map(Product::getId).toList();
        var byProduct = variants.findForAssistant(ids).stream()
                .filter(v -> v.isActive() && v.isStockInitialized() && v.getStockQuantity() > 0
                        && v.getColor().isActive() && v.getSize().isActive())
                .filter(v -> constraints.matchesVariant(v.getColor().getName(), v.getSize().getLabel()))
                .collect(java.util.stream.Collectors.groupingBy(v -> v.getProduct().getId()));
        var priceMap = promotions.prices(visible);
        var result = new ArrayList<SearchCandidate>();
        for (var p : visible) {
            if (!constraints.matchesType(p)) continue;
            var effectivePrice = priceMap.getOrDefault(p.getId(), p.getPrice());
            if (effectivePrice == null || !constraints.matchesProduct(effectivePrice, p.getGender())) continue;
            var available = byProduct.getOrDefault(p.getId(), List.of()).stream()
                    .map(v -> new AssistantProduct.AvailableVariant(v.getColor().getName(),
                            v.getSize().getLabel(), v.getStockQuantity()))
                    .toList();
            if (available.isEmpty()) continue;
            result.add(new SearchCandidate(
                    new AssistantProduct(p.getId(), p.getName(), p.getSlug(), effectivePrice, available),
                    p.getCategory().getName(),
                    Objects.toString(p.getMaterial(), ""),
                    Objects.toString(p.getDescription(), ""),
                    p.getGender()
            ));
        }
        return result;
    }

    public static AssistantProduct prioritizeColor(AssistantProduct product, String preferredColor) {
        if (preferredColor == null || preferredColor.isBlank() || product.variants().size() <= 1) return product;
        String target = AssistantSearchConstraints.normalize(preferredColor).trim();
        if (target.isEmpty()) return product;
        var sorted = new ArrayList<>(product.variants());
        sorted.sort(Comparator.comparingInt(v -> {
            String vc = AssistantSearchConstraints.normalize(v.color()).trim();
            if (vc.equals(target)) return 0;
            if (vc.contains(target) || target.contains(vc)) return 1;
            return 2;
        }));
        return new AssistantProduct(product.id(), product.name(), product.slug(), product.price(), List.copyOf(sorted));
    }

    private boolean visible(Product product) {
        return product.getLifecycleStatus() == Product.LifecycleStatus.ACTIVE && product.getCategory().isActive();
    }

    @Transactional(readOnly = true)
    public List<Long> comparisonIds(String name) {
        return products.findVisibleComparisonIds(name.trim(), Product.LifecycleStatus.ACTIVE);
    }

    @Transactional(readOnly = true)
    public List<AssistantComparison.Product> comparisonProducts(List<Long> ids) {
        if (ids.isEmpty()) return List.of();
        var available = variants.findForAssistant(ids).stream()
                .filter(v -> v.isActive() && v.isStockInitialized() && v.getStockQuantity() > 0
                        && v.getColor().isActive() && v.getSize().isActive())
                .collect(java.util.stream.Collectors.groupingBy(v -> v.getProduct().getId()));
        var current = new HashMap<Long, AssistantComparison.Product>();
        for (var product : products.findAllById(ids)) {
            if (!visible(product)) continue;
            var options = available.getOrDefault(product.getId(), List.of()).stream()
                    .map(v -> new AssistantProduct.AvailableVariant(v.getColor().getName(),
                            v.getSize().getLabel(), v.getStockQuantity())).toList();
            current.put(product.getId(), new AssistantComparison.Product(product.getId(), product.getName(),
                    product.getSlug(), product.getCategory().getName(), product.getMaterial(),
                    product.getDescription(), gender(product), promotions.price(product.getId(), product.getPrice()), options, List.of()));
        }
        return ids.stream().map(current::get).filter(Objects::nonNull).toList();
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
