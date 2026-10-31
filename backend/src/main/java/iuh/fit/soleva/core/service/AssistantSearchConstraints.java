package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.entity.Product;
import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.regex.Pattern;

/** Explicit common constraints are enforced against live SQL data, not similarity scores. */
public record AssistantSearchConstraints(BigDecimal maxPrice, String size, String color, Product.Gender gender) {
    public static AssistantSearchConstraints parse(String text) {
        String normalized = normalize(text);
        var budget = Pattern.compile("(?:duoi|toi da|khong qua|ngan sach)\\s*(\\d+(?:[.,]\\d{3})+|\\d+(?:[.,]\\d+)?)\\s*(trieu|tr|nghin|ngan|k|vnd|dong)?\\b").matcher(normalized);
        BigDecimal max = null;
        while (budget.find()) {
            String amount = budget.group(1);
            if (amount.matches("\\d{1,3}(?:[.,]\\d{3})+")) amount = amount.replaceAll("[.,]", "");
            max = new BigDecimal(amount.replace(',', '.'));
            String unit = budget.group(2);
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
        return new AssistantSearchConstraints(max, size, color, gender);
    }

    public boolean matchesProduct(BigDecimal price, Product.Gender productGender) {
        return (maxPrice == null || price.compareTo(maxPrice) <= 0)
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
