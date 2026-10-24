package iuh.fit.soleva.core.dto;

import iuh.fit.soleva.core.entity.Product.Gender;
import jakarta.validation.constraints.*;

import java.util.List;

public final class CatalogAttributeDtos {
    private CatalogAttributeDtos() {}

    public record ColorInput(
            @NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{1,32}") String code,
            @NotBlank @Size(max = 80) String name,
            @NotNull @Pattern(regexp = "#[0-9a-fA-F]{6}") String hexValue,
            @NotNull Boolean active,
            @PositiveOrZero Long version
    ) {}

    public record ColorView(Long id, long version, String code, String name, String hexValue, boolean active) {}

    public record SizeInput(
            @NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{1,32}") String code,
            @NotBlank @Size(max = 32) String label,
            @NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{1,16}") String system,
            @PositiveOrZero int sortOrder,
            @NotNull Boolean active,
            @PositiveOrZero Long version
    ) {}

    public record SizeView(Long id, long version, String code, String label, String system, int sortOrder, boolean active) {}

    public record Attributes(List<ColorView> colors, List<SizeView> sizes, List<Gender> genders, List<String> sortOptions) {}
}
