package iuh.fit.soleva.core.dto;

// Dữ liệu trả về cho client; controller không trả trực tiếp entity JPA.
public record CategoryResponse(
        Long id,
        String code,
        String name,
        String slug,
        String description,
        boolean active
) {
}
