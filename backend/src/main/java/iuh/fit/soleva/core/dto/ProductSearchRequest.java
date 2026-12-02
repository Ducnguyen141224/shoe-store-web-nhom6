package iuh.fit.soleva.core.dto;

import iuh.fit.soleva.core.entity.Product.Gender;
import iuh.fit.soleva.core.entity.Product.LifecycleStatus;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.List;

public record ProductSearchRequest(
        @Size(max = 200) String q,
        @Positive Long categoryId,
        @Size(max = 100) List<@Positive Long> categoryIds,
        Gender gender,
        @Size(max = 100) List<@Positive Long> colorIds,
        @Size(max = 100) List<@Positive Long> sizeIds,
        @DecimalMin("0.00") @Digits(integer = 13, fraction = 2) BigDecimal minPrice,
        @DecimalMin("0.00") @Digits(integer = 13, fraction = 2) BigDecimal maxPrice,
        Boolean availability,
        LifecycleStatus lifecycleStatus,
        String sort,
        @Min(0) Integer page,
        @Min(1) @Max(100) Integer size,
        Boolean onSale
) {}
