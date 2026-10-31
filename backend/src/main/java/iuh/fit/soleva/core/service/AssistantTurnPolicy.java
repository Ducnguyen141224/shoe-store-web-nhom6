package iuh.fit.soleva.core.service;

/** Excludes social/explanation turns; remaining turns may search only if the model needs catalog data. */
public final class AssistantTurnPolicy {
    private AssistantTurnPolicy() { }

    public static boolean allowsCatalog(String message) {
        String text = AssistantSearchConstraints.normalize(message).trim()
                .replaceAll("[!?.…,]+", " ").replaceAll("\\s+", " ").trim();
        if (text.matches("(?:xin chao|chao|hello|hi|hey|cam on|thank you|thanks|ok|oke|okay|tam biet|bye)(?:\\s+(?:ban|sole|nhe|nha|a|nhieu|rat nhieu|shop))*")) return false;
        if (text.matches("(?s).*(?:khong can|dung|ngung|thoi) (?:goi y|tim|hien thi|hien|liet ke) (?:san pham|giay).*")) return false;
        // General explanations should not trigger product recommendations. An explicit search request takes precedence.
        boolean wantsSearch = text.matches("(?s).*(?:tim |goi y |de xuat |tu van |cho xem |them .*gio|bo .*gio|so sanh ).*");
        boolean explanation = text.matches("(?s).*(?:la gi|tai sao|vi sao|giai thich|hoat dong the nao|cach hoat dong|cam on|xin chao|chao ban|chinh sach|doi tra|bao hanh|van chuyen|phi ship).*");
        return wantsSearch || !explanation;
    }

    public static String plainReply(String reply) {
        return reply.replaceAll("(?m)^\\h*\\*\\h+", "- ").replace("*", "").trim();
    }
}
