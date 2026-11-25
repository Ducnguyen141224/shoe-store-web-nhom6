package iuh.fit.soleva.core.dto;

import java.math.BigDecimal;
import java.util.List;

/** Public catalog facts and explicit user requirements for a comparison turn. */
public record AssistantComparison(List<Product> products, Needs needs,
                                  List<String> questions, List<String> notices) {
    public record Needs(String purpose, BigDecimal minPrice, BigDecimal maxPrice, String color, String size, String gender, boolean unlimitedBudget) {
        public Needs(String purpose, BigDecimal maxPrice, String color, String size, String gender, boolean unlimitedBudget) {
            this(purpose, null, maxPrice, color, size, gender, unlimitedBudget);
        }

        public boolean invalidBudget() {
            return minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0;
        }
    }

    public record Product(Long id, String name, String slug, String category, String material,
                          String description, String gender, BigDecimal price,
                          List<AssistantProduct.AvailableVariant> variants, List<String> limitations) {
        public AssistantProduct card() {
            return new AssistantProduct(id, name, slug, price, variants);
        }

        public Product withLimitations(List<String> reasons) {
            return new Product(id, name, slug, category, material, description, gender, price, variants, reasons);
        }
    }
}
