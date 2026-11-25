package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.AssistantComparison;
import iuh.fit.soleva.core.dto.AssistantOutfit.StylingPreference;

import java.util.EnumSet;
import java.util.Objects;
import java.util.regex.Pattern;

/** A customer's requested direction is distinct from the style observed in a photo. */
final class AssistantOutfitStyling {
    private AssistantOutfitStyling() { }
    private static final String ELEGANT = "thanh lich|lich su|gon gang|toi gian|smart casual|elegant|minimalist";
    private static final String SPORTY = "the thao|nang dong|sporty|streetwear";
    private static final Pattern CHOICE = Pattern.compile("\\b(" + ELEGANT + "|" + SPORTY + ")\\b");
    private static final Pattern ELEGANT_FEATURE = Pattern.compile("\\b(thanh lich|lich su|toi gian|gon gang|phom gon|co thap|co dien|minimalist)\\b");
    private static final Pattern SPORTY_FEATURE = Pattern.compile("\\b(phom trail|kieu dang the thao|thiet ke the thao|phong cach the thao|the thao|nang dong|running|training)\\b");

    record Choice(boolean stated, StylingPreference preference) { }
    record Match(String trait, String sentence) { }

    static Choice choice(String message) {
        String text = normalize(message);
        if (text.matches("(?s).*(?:phong cach nao cung duoc|kieu nao cung duoc|ca hai(?: deu)? (?:duoc|phu hop)|khong (?:yeu cau|uu tien|gioi han) phong cach).*"))
            return new Choice(true, StylingPreference.ANY);
        if (text.matches("(?s).*(?:" + ELEGANT + ")\\s+(?:hay|hoac|va)\\s+(?:" + SPORTY + ").*")
                || text.matches("(?s).*(?:" + SPORTY + ")\\s+(?:hay|hoac|va)\\s+(?:" + ELEGANT + ").*"))
            return new Choice(true, null);
        String remainder = CHOICE.matcher(text).replaceAll("").replaceAll("\\b(minh|toi|thich|chon|uu tien|nhe|nha|a|va|hon)\\b|[,!.?]", "").trim();
        boolean shortAnswer = remainder.isBlank();
        var choices = EnumSet.noneOf(StylingPreference.class);
        boolean stated = false;
        var matcher = CHOICE.matcher(text);
        while (matcher.find()) {
            String prefix = text.substring(0, matcher.start());
            boolean intent = prefix.matches("(?s).*\\b(?:thich|muon|uu tien|chon|phoi|phong cach|theo huong|theo kieu|kieu|sang|giay)\\s*(?:that |hon |mot chut )?$");
            if (!shortAnswer && !intent) continue;
            stated = true;
            if (negated(prefix)) continue;
            // A stated replacement such as "đổi từ ... sang ..." wins over the earlier option.
            if (prefix.matches("(?s).*\\bsang\\s*$")) choices.clear();
            choices.add(matcher.group().matches(ELEGANT) ? StylingPreference.ELEGANT : StylingPreference.SPORTY);
        }
        return new Choice(stated, choices.size() == 1 ? choices.iterator().next() : null);
    }

    static Match match(AssistantComparison.Product product, StylingPreference preference) {
        if (preference == null || preference == StylingPreference.ANY) return null;
        Pattern features = preference == StylingPreference.ELEGANT ? ELEGANT_FEATURE : SPORTY_FEATURE;
        // Names, soles/grip, materials and broad categories alone do not prove a silhouette/style.
        for (String sentence : Objects.toString(product.description(), "").split("(?<=[.!?])\\s+|\\R+")) {
            String compact = sentence.trim().replaceAll("\\s+", " ").replaceFirst("[.!?…]+$", "");
            if (compact.isBlank() || compact.length() > 240) continue;
            String normalized = normalize(compact);
            var feature = features.matcher(normalized);
            while (feature.find()) if (!negated(normalized.substring(0, feature.start())))
                return new Match(compact.substring(feature.start(), feature.end()), compact);
        }
        return null;
    }

    static String label(StylingPreference preference) {
        return switch (preference) {
            case ELEGANT -> "gọn gàng, thanh lịch";
            case SPORTY -> "năng động, thể thao";
            case ANY -> "linh hoạt, không giới hạn phong cách";
        };
    }

    static String queryHint(StylingPreference preference) {
        return switch (preference) {
            case ELEGANT -> "thanh lịch, phom gọn, cổ thấp, tối giản, cổ điển";
            case SPORTY -> "năng động, kiểu dáng thể thao, thiết kế thể thao, phom trail";
            case ANY -> "linh hoạt theo bộ đồ";
        };
    }

    private static boolean negated(String prefix) {
        String clause = prefix.replaceFirst("(?s)^.*[,;.!?]", "");
        return clause.matches("(?s).*\\b(?:khong|chang|dung)\\s+(?:(?:thich|muon|chon|uu tien|phai|co|can|theo|phong cach|thiet ke|kieu dang|kieu|phom|giay|dep)\\s+)*$");
    }

    private static String normalize(String value) {
        return AssistantSearchConstraints.normalize(value).replaceAll("\\s+", " ").trim();
    }
}
