package iuh.fit.soleva.core.dto;

import iuh.fit.soleva.core.entity.Product.Gender;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;

// Khi tạo: bỏ version. Khi sửa: gửi version lấy từ response mới nhất.
// Không nhận lifecycleStatus hoặc badge trong body này.
public record ProductRequest(
        @NotNull @Positive Long categoryId,
        @NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{1,64}") String code,
        @NotBlank @Size(max = 200) String name,
        // Tự tạo khi thêm mới; giữ đường dẫn cũ khi sửa nếu không gửi slug.
        @Size(max = 180)
        @Pattern(regexp = "(?:[a-z0-9]+(?:-[a-z0-9]+)*)?") String slug,
        @Size(max = 10000) String description,
        @Size(max = 1000) String material,
        Gender gender,
        @DecimalMin("0") @Digits(integer = 19, fraction = 0) BigDecimal price,
        @DecimalMin("0") @Digits(integer = 19, fraction = 0) BigDecimal compareAtPrice,
        @PositiveOrZero Long version
) {
}
