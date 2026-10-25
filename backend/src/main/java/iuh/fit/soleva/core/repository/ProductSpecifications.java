package iuh.fit.soleva.core.repository;

import iuh.fit.soleva.core.dto.ProductSearchRequest;
import iuh.fit.soleva.core.entity.Product;
import iuh.fit.soleva.core.entity.ProductVariant;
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
            if (filter.minPrice() != null) conditions.add(cb.ge(product.get("price"), filter.minPrice()));
            if (filter.maxPrice() != null) conditions.add(cb.le(product.get("price"), filter.maxPrice()));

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
