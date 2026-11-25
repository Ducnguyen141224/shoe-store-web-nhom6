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

    /** A request for a personal recommendation, rather than a product action or a social turn. */
    public static boolean asksPersonalRecommendation(String message) {
        String text = AssistantSearchConstraints.normalize(message);
        boolean recommendation = text.matches("(?s).*\\b(goi y|de xuat|tu van)\\b.*");
        boolean personal = text.matches("(?s).*(phu hop(?: nhat)? (?:voi |cho )?(?:toi|minh)\\b"
                + "|(?:cho|voi) (?:toi|minh)\\b|so thich (?:cua )?(?:toi|minh)\\b|ca nhan\\b|lich su\\b|tuong tac\\b|toi (?:vua|da) xem\\b).*");
        boolean generalRequest = text.trim().matches("(?:goi y|de xuat|tu van) (?:cho )?(?:toi|minh)[!?.… ]*");
        return recommendation && (personal || generalRequest);
    }

    /** Only concrete user text is considered; the caller excludes assistant/client-supplied history. */
    public static boolean hasShoppingNeeds(String message) {
        var constraints = AssistantSearchConstraints.parse(message);
        if (constraints.minPrice()!=null || constraints.maxPrice()!=null || constraints.size()!=null || constraints.color()!=null || constraints.gender()!=null)
            return true;
        String text = AssistantSearchConstraints.normalize(message);
        return text.matches("(?s).*\\b(di hoc|di lam|di choi|di bo|chay bo|tap gym|tap luyen|du lich"
                + "|the thao|canvas|sandal|sneaker|boot|em chan|nhe chan|thoang khi|chong truot)\\b.*");
    }
}
