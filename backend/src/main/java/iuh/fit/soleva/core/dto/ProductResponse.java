package iuh.fit.soleva.core.dto;

import iuh.fit.soleva.core.entity.Product.Gender;
import iuh.fit.soleva.core.entity.Product.LifecycleStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record ProductResponse(
        Long id,
        long version,
        CategoryResponse category,
        String code,
        String name,
        String slug,
        String description,
        String material,
        Gender gender,
        BigDecimal price,
        BigDecimal compareAtPrice,
        LifecycleStatus lifecycleStatus,
        List<String> badges,
        Instant publishedAt
) {
}
