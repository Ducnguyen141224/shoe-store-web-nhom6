package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.entity.Product;
import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.regex.Pattern;

/** Explicit common constraints are enforced against live SQL data, not similarity scores. */
public record AssistantSearchConstraints(BigDecimal maxPrice, String size, String color, Product.Gender gender,
                                         boolean exclusivePrice, String productType) {
    public AssistantSearchConstraints(BigDecimal maxPrice, String size, String color, Product.Gender gender) {
        this(maxPrice, size, color, gender, false, null);
    }

    public static AssistantSearchConstraints parse(String text) {
        String normalized = normalize(text);
        var budget = Pattern.compile("(duoi|toi da|khong qua|ngan sach)\\s*(\\d+(?:[.,]\\d{3})+|\\d+(?:[.,]\\d+)?)\\s*(trieu|tr|nghin|ngan|k|vnd|dong)?\\b").matcher(normalized);
        BigDecimal max = null;
        boolean exclusive = false;
        while (budget.find()) {
            exclusive = "duoi".equals(budget.group(1));
            String amount = budget.group(2);
            if (amount.matches("\\d{1,3}(?:[.,]\\d{3})+")) amount = amount.replaceAll("[.,]", "");
            max = new BigDecimal(amount.replace(',', '.'));
            String unit = budget.group(3);
            if (unit != null) max = max.multiply(new BigDecimal(switch (unit) {
                case "trieu", "tr" -> "1000000";
                case "nghin", "ngan", "k" -> "1000";
                default -> "1";
            }));
        }
        var sizeMatch = Pattern.compile("(?:size|co)\\s*(\\d{2}(?:[.,]5)?)\\b").matcher(normalized);
        String size = null;
        while (sizeMatch.find()) size = sizeMatch.group(1).replace(',', '.');
        String color = null;
        var colorMatch = Pattern.compile("mau\\s+(den|trang|xanh|do|hong|vang|nau|xam|be)\\b").matcher(normalized);
        while (colorMatch.find()) color = colorMatch.group(1);
        Product.Gender gender = null;
        var genderMatch = Pattern.compile("\\b(nam|nu)\\b").matcher(normalized);
        while (genderMatch.find()) gender = "nu".equals(genderMatch.group(1)) ? Product.Gender.FEMALE : Product.Gender.MALE;
        String type = null;
        String typeText = normalized.replace("giay dep", "giay");
        var typeMatch = Pattern.compile("\\b(sandal|dep|boot|canvas|chay bo|the thao|thoi trang|cong so)\\b").matcher(typeText);
        while (typeMatch.find()) {
            String prefix = typeText.substring(0, typeMatch.start());
            if (!prefix.matches("(?s).*\\bkhong (?:can|muon|lay)(?: giay)?\\s*$")) type = typeMatch.group(1);
        }
        return new AssistantSearchConstraints(max, size, color, gender, exclusive, type);
    }

    public AssistantSearchConstraints overrideWith(AssistantSearchConstraints required) {
        return new AssistantSearchConstraints(required.maxPrice != null ? required.maxPrice : maxPrice,
                required.size != null ? required.size : size, required.color != null ? required.color : color,
                required.gender != null ? required.gender : gender,
                required.maxPrice != null ? required.exclusivePrice : exclusivePrice,
                required.productType != null ? required.productType : productType);
    }

    public boolean matchesType(Product product) {
        if (productType == null) return true;
        String text = normalize(product.getCategory().getName() + " " + product.getName() + " "
                + java.util.Objects.toString(product.getDescription(), ""));
        return Pattern.compile("\\b" + productType + "\\b").matcher(text).find();
    }

    public boolean matchesProduct(BigDecimal price, Product.Gender productGender) {
        return (maxPrice == null || (exclusivePrice ? price.compareTo(maxPrice) < 0 : price.compareTo(maxPrice) <= 0))
                && (gender == null || productGender == gender || productGender == Product.Gender.UNISEX);
    }

    public boolean matchesVariant(String variantColor, String variantSize) {
        return (size == null || normalize(variantSize).equals(size))
                && (color == null || normalize(variantColor).contains(color));
    }

    static String normalize(String value) {
        return Normalizer.normalize(value.toLowerCase(java.util.Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").replace('đ', 'd');
    }
}
