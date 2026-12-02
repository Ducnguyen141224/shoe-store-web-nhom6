package iuh.fit.soleva.core.repository;

import iuh.fit.soleva.core.dto.ProductSearchRequest;
import iuh.fit.soleva.core.entity.Product;
import iuh.fit.soleva.core.entity.ProductVariant;
import iuh.fit.soleva.core.entity.Promotion;
import jakarta.persistence.criteria.*;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.Locale;

public final class ProductSpecifications {
    private ProductSpecifications() {}

    public static Specification<Product> search(ProductSearchRequest filter, boolean admin) {
        return (product, query, cb) -> {
            var conditions = new ArrayList<Predicate>();
            if (!admin) {
                conditions.add(cb.equal(product.get("lifecycleStatus"), Product.LifecycleStatus.ACTIVE));
                conditions.add(cb.isTrue(product.get("category").get("active")));
            } else if (filter.lifecycleStatus() != null) {
                conditions.add(cb.equal(product.get("lifecycleStatus"), filter.lifecycleStatus()));
            }
            if (filter.q() != null && !filter.q().isBlank()) {
                String keyword = "%" + filter.q().trim().toLowerCase(Locale.ROOT)
                        .replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
                conditions.add(cb.or(cb.like(cb.lower(product.get("name")), keyword, '!'), cb.like(cb.lower(product.get("code")), keyword, '!')));
            }
            if (filter.categoryId() != null) conditions.add(cb.equal(product.get("category").get("id"), filter.categoryId()));
            if (filter.categoryIds() != null && !filter.categoryIds().isEmpty()) conditions.add(product.get("category").get("id").in(filter.categoryIds()));
            if (filter.gender() != null) conditions.add(cb.equal(product.get("gender"), filter.gender()));
            Expression<java.math.BigDecimal> price = product.get("price");
            boolean priceSort = "price-asc".equals(filter.sort()) || "price-desc".equals(filter.sort());
            if (!admin && (filter.minPrice() != null || filter.maxPrice() != null || priceSort || Boolean.TRUE.equals(filter.onSale())))
                price = effectivePrice(query, cb, product);
            if (Boolean.TRUE.equals(filter.onSale())) {
                // Match the SALE badge: an active promotion or a higher reference price.
                conditions.add(cb.or(cb.lessThan(price, product.<java.math.BigDecimal>get("price")),
                        cb.greaterThan(product.<java.math.BigDecimal>get("compareAtPrice"), price)));
            }
            if (filter.minPrice() != null) conditions.add(cb.ge(price, filter.minPrice()));
            if (filter.maxPrice() != null) conditions.add(cb.le(price, filter.maxPrice()));
            if (!admin && priceSort && query.getResultType() != Long.class && query.getResultType() != long.class)
                query.orderBy("price-asc".equals(filter.sort()) ? cb.asc(price) : cb.desc(price), cb.asc(product.get("id")));

            boolean colors = filter.colorIds() != null && !filter.colorIds().isEmpty();
            boolean sizes = filter.sizeIds() != null && !filter.sizeIds().isEmpty();
            if (colors || sizes || filter.availability() != null) {
                // Cùng một subquery/variant phải thỏa cả màu, size và tồn: không ghép nhầm hai biến thể.
                if (Boolean.FALSE.equals(filter.availability()) && (colors || sizes)) {
                    conditions.add(cb.exists(matchingVariant(query, cb, product, filter, false)));
                }
                var variant = matchingVariant(query, cb, product, filter, filter.availability() != null);
                conditions.add(Boolean.FALSE.equals(filter.availability()) ? cb.not(cb.exists(variant)) : cb.exists(variant));
            }
            return cb.and(conditions.toArray(Predicate[]::new));
        };
    }

    private static Expression<java.math.BigDecimal> effectivePrice(CriteriaQuery<?> query, CriteriaBuilder cb, Root<Product> product) {
        var sub = query.subquery(java.math.BigDecimal.class);
        var promotion = sub.from(Promotion.class);
        var now = java.time.Instant.now();
        Expression<java.math.BigDecimal> base = product.get("price");
        var percent = cb.function("round", java.math.BigDecimal.class,
                cb.quot(cb.prod(base, promotion.<java.math.BigDecimal>get("discountValue")), cb.literal(100)), cb.literal(0));
        var discount = cb.<java.math.BigDecimal>selectCase().when(cb.equal(promotion.get("discountType"), "PERCENT"), percent)
                .otherwise(promotion.<java.math.BigDecimal>get("discountValue"));
        sub.select(cb.min(cb.function("greatest", java.math.BigDecimal.class, cb.diff(base, discount), cb.literal(java.math.BigDecimal.ONE))))
                .where(cb.equal(promotion.join("productIds"), product.get("id")), cb.isTrue(promotion.get("active")),
                        cb.lessThanOrEqualTo(promotion.get("startsAt"), now), cb.greaterThan(promotion.get("endsAt"), now));
        return cb.coalesce(sub, base);
    }

    private static Subquery<Long> matchingVariant(CriteriaQuery<?> query, CriteriaBuilder cb, Root<Product> product,
                                                 ProductSearchRequest filter, boolean requireStock) {
        var subquery = query.subquery(Long.class);
        var variant = subquery.from(ProductVariant.class);
        var conditions = new ArrayList<Predicate>();
        conditions.add(cb.equal(variant.get("product"), product));
        conditions.add(cb.isTrue(variant.get("active")));
        conditions.add(cb.isTrue(variant.get("color").get("active")));
        conditions.add(cb.isTrue(variant.get("size").get("active")));
        conditions.add(cb.isTrue(variant.get("stockInitialized")));
        if (filter.colorIds() != null && !filter.colorIds().isEmpty()) conditions.add(variant.get("color").get("id").in(filter.colorIds()));
        if (filter.sizeIds() != null && !filter.sizeIds().isEmpty()) conditions.add(variant.get("size").get("id").in(filter.sizeIds()));
        if (requireStock) conditions.add(cb.gt(variant.get("stockQuantity"), 0));
        return subquery.select(variant.get("id")).where(conditions.toArray(Predicate[]::new));
    }
}
