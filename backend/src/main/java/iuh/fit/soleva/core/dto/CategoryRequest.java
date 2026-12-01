package iuh.fit.soleva.core.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// Dữ liệu client được phép gửi khi thêm hoặc sửa danh mục.
public record CategoryRequest(
        @NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{1,64}") String code,
        @NotBlank @Size(max = 160) String name,
        // Bỏ trống để tự tạo khi thêm mới; khi sửa sẽ giữ đường dẫn hiện có.
        @Size(max = 180)
        @Pattern(regexp = "(?:[a-z0-9]+(?:-[a-z0-9]+)*)?") String slug,
        @Size(max = 2000) String description,
        @NotNull Boolean active
) {
}
