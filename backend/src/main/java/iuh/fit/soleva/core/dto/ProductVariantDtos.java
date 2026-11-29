package iuh.fit.soleva.core.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.List;

public final class ProductVariantDtos {
    private ProductVariantDtos() {}

    public record VariantInput(
            @NotNull @Positive Long colorId,
            @NotNull @Positive Long sizeId,
            @NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{1,100}") String sku,
            @PositiveOrZero int initialStock,
            @NotNull Boolean active
    ) {}

    public record VariantBatch(
            @NotNull @PositiveOrZero Long productVersion,
            @NotEmpty @Size(max = 200) List<@Valid VariantInput> variants
    ) {}

    public record VariantDetails(
            @NotNull @Positive Long colorId,
            @NotNull @Positive Long sizeId,
            @NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{1,100}") String sku
    ) {}

    public record VariantPatch(
            @NotNull Boolean active,
            @NotNull @PositiveOrZero Long version,
            @Valid VariantDetails details
    ) {
        public VariantPatch(Boolean active, Long version) {
            this(active, version, null);
        }
    }

    public record VariantView(
            Long variantId, long version, String sku,
            CatalogAttributeDtos.ColorView color, CatalogAttributeDtos.SizeView size,
            BigDecimal unitPrice, boolean active, int availableQuantity, boolean available
    ) {}

    public record BatchResult(Long productId, long productVersion, List<VariantView> variants) {}

    public record MutationResult(Long productId, long productVersion, VariantView variant) {}
}
