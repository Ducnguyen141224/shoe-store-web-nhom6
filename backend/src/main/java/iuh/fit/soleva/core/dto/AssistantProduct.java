package iuh.fit.soleva.core.dto;

import java.math.BigDecimal;
import java.util.List;

public record AssistantProduct(Long id, String name, String slug, BigDecimal price,
                               List<AvailableVariant> variants) {
    public record AvailableVariant(String color, String size, int quantity) { }
}
