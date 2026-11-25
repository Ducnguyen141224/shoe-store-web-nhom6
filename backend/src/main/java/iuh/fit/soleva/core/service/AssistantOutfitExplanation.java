package iuh.fit.soleva.core.service;

import com.fasterxml.jackson.databind.JsonNode;
import iuh.fit.soleva.core.dto.AssistantComparison;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Styling opinions are separate from product facts, which are rendered from the catalog itself. */
final class AssistantOutfitExplanation {
    private AssistantOutfitExplanation() { }

    record Explanation(String reason, List<String> evidence) { }
    private record Fact(String field, String text) { }

    static Explanation create(AssistantComparison.Product product, String footwear, String color,
                              String strategy, String reference, JsonNode proposedEvidence) {
        return create(product, footwear, color, strategy, reference, proposedEvidence, null);
    }

    static Explanation create(AssistantComparison.Product product, String footwear, String color,
                              String strategy, String reference, JsonNode proposedEvidence,
                              iuh.fit.soleva.core.dto.AssistantOutfit.StylingPreference preference) {
        var verified = new ArrayList<Fact>();
        if (proposedEvidence.isArray()) for (var item : proposedEvidence) {
            String field = item.path("field").asText("");
            String quote = compact(item.path("quote").asText(""));
            String source = switch (field) {
                case "description" -> product.description();
                case "material" -> product.material();
                case "category" -> product.category();
                default -> null;
            };
            if (quote.isBlank() || quote.length() > 200 || source == null || !contains(source, quote)) continue;
            // Expand an excerpt to its catalog sentence so omitted negations cannot reverse a claim.
            String fragment = quote.replaceFirst("[.!?…]+$", "").trim();
            String sentence = sentences(source).stream().filter(s -> contains(s, fragment)).findFirst().orElse(null);
            if (sentence != null && verified.size() < 2) verified.add(new Fact(field, sentence));
        }
        if (verified.isEmpty()) return null;

        String styling = styling(footwear, color, strategy, reference);
        if (styling == null) return null;
        if (preference != null && preference != iuh.fit.soleva.core.dto.AssistantOutfit.StylingPreference.ANY) {
            var match = AssistantOutfitStyling.match(product, preference);
            if (match == null) return null;
            String styleReason = "Với hướng phối " + AssistantOutfitStyling.label(preference) + ", catalog nêu chi tiết “"
                    + match.trait() + "” ở " + product.name() + "; đây là một gợi ý theo hướng "
                    + (preference == iuh.fit.soleva.core.dto.AssistantOutfit.StylingPreference.ELEGANT ? "gọn gàng cho bộ đồ này." : "năng động cho bộ đồ này.");
            return new Explanation(styling + " " + styleReason, List.of(match.sentence()));
        }
        Fact detail = verified.stream().filter(f -> !f.field.equals("category")).findFirst().orElse(null);
        // A category-only model answer can still use an individual product's trusted public description.
        if (detail == null) detail = firstFact("description", product.description());
        if (detail == null) detail = firstFact("material", product.material());
        if (detail == null) detail = verified.getFirst();

        String detailText = switch (detail.field) {
            case "material" -> "Chất liệu của " + product.name() + " theo catalog: “" + detail.text + "”.";
            case "description" -> "Catalog mô tả " + product.name() + ": “" + detail.text + "”.";
            default -> "Mẫu thuộc danh mục “" + detail.text + "”; gợi ý này chủ yếu dựa vào cách phối màu.";
        };
        var evidence = new ArrayList<String>();
        evidence.add(detail.text);
        for (var fact : verified) if (evidence.size() < 2 && !evidence.contains(fact.text)) evidence.add(fact.text);
        return new Explanation(styling + " " + detailText, List.copyOf(evidence));
    }

    private static String styling(String footwear, String color, String strategy, String reference) {
        boolean sameColor = containsColor(reference, color);
        boolean neutral = normalize(color).matches(".*\\b(trang|den|kem|be|xam|nau)\\b.*");
        // OCCASION must also explain a concrete relationship, rather than repeat a broad category.
        String relationship = strategy;
        if (strategy.equals("OCCASION")) {
            if (sameColor) relationship = "TONAL";
            else if (neutral) relationship = "NEUTRAL";
            else relationship = "CONTRAST";
        }
        String subject = footwear + " màu " + color;
        return switch (relationship) {
            case "TONAL" -> sameColor ? "Gợi ý phối đồng điệu: " + subject + " lặp lại sắc màu trong “" + reference + "”, tạo sự liền mạch về màu." : null;
            case "NEUTRAL" -> {
                if (!neutral) yield null;
                String opening = "Gợi ý phối màu trung tính: " + subject;
                if (sameColor) yield opening + " giữ cùng tông với “" + reference + "”, giúp tổng thể liền mạch.";
                if (normalize(color).matches(".*\\b(trang|kem|be)\\b.*") && containsColor(reference, "đen"))
                    yield opening + " tạo điểm sáng bên cạnh “" + reference + "”.";
                yield opening + " làm nền trung tính khi kết hợp với “" + reference + "”.";
            }
            case "CONTRAST" -> !sameColor ? "Gợi ý tạo điểm nhấn: " + subject + " khác màu chi tiết “" + reference + "”, là một cách tạo điểm nhấn về màu." : null;
            default -> null;
        };
    }

    private static Fact firstFact(String field, String source) {
        var sentences = sentences(source);
        return sentences.isEmpty() ? null : new Fact(field, sentences.getFirst());
    }

    private static List<String> sentences(String source) {
        if (source == null || source.isBlank()) return List.of();
        return java.util.Arrays.stream(source.trim().split("(?<=[.!?])\\s+|\\R+"))
                .map(AssistantOutfitExplanation::compact).map(s -> s.replaceFirst("[.!?…]+$", "").trim())
                .filter(s -> !s.isBlank() && s.length() <= 240).toList();
    }

    private static boolean containsColor(String text, String color) {
        return java.util.regex.Pattern.compile("(?<![a-z])" + java.util.regex.Pattern.quote(normalize(color)) + "(?![a-z])")
                .matcher(normalize(text)).find();
    }

    private static boolean contains(String source, String quote) {
        return compact(source).toLowerCase(Locale.ROOT).contains(compact(quote).toLowerCase(Locale.ROOT));
    }

    private static String compact(String value) { return value.trim().replaceAll("\\s+", " "); }
    private static String normalize(String value) { return AssistantSearchConstraints.normalize(compact(value)); }
}
