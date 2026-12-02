package iuh.fit.soleva.core.service;

public final class AssistantTurnPolicy {

    private static final String SOCIAL_MESSAGE =
            "(?:xin chao|chao|hello|hi|hey|cam on|thank you|thanks|ok|oke|okay|tam biet|bye)"
                    + "(?:\\s+(?:ban|sole|nhe|nha|a|nhieu|rat nhieu|shop))*";
    private static final String STOP_RECOMMENDATION =
            "(?s).*(?:khong can|dung|ngung|thoi) (?:goi y|tim|hien thi|hien|liet ke) (?:san pham|giay).*";
    private static final String EXPLAIN_RECOMMENDATION =
            "(?s).*(?:tai sao|vi sao|ly do|giai thich).*\\b(?:goi y|de xuat)\\b.*";
    private static final String PRODUCT_ACTION =
            "(?s).*\\b(?:tim|cho xem|liet ke|them|dat|mua|so sanh)\\b.*";
    private static final String MORE_RECOMMENDATIONS =
            "(?s).*\\b(?:goi y|de xuat) (?:them|khac|lai|moi)\\b.*";
    private static final String SEARCH_REQUEST =
            "(?s).*(?:tim |goi y |de xuat |tu van |cho xem |them .*gio|bo .*gio|so sanh ).*";
    private static final String EXPLICIT_CATALOG_REQUEST =
            "(?s).*(?:tim |goi y |de xuat |cho xem |them .*gio|bo .*gio|so sanh |tu van (?:giay|dep|sandal|sneaker|boot|chon)\\b).*";
    private static final String GENERAL_EXPLANATION =
            "(?s).*(?:la gi|tai sao|vi sao|giai thich|hoat dong the nao|cach hoat dong|cam on|xin chao|chao ban|chinh sach|doi tra|tra hang|hoan tien|hoan tra|huy don|bao hanh|van chuyen|phi ship).*";

    private AssistantTurnPolicy() {
    }

    public static boolean allowsCatalog(String message) {
        if (AssistantGuardrail.evaluateInput(message) != AssistantGuardrail.Decision.ALLOW) {
            return false;
        }
        String text = cleanMessage(message);

        if (text.matches(SOCIAL_MESSAGE)) {
            return false;
        }
        if (text.matches(STOP_RECOMMENDATION)) {
            return false;
        }

        boolean asksWhy = text.matches(EXPLAIN_RECOMMENDATION);
        String textWithoutRecommendationWords = text.replaceAll("(?:goi y|de xuat)", " ");
        boolean requestsAnotherAction = textWithoutRecommendationWords.matches(PRODUCT_ACTION)
                || text.matches(MORE_RECOMMENDATIONS);
        if (asksWhy && !requestsAnotherAction) {
            return false;
        }

        if (AssistantOrderLookupService.isOrderLookupRequest(message)) {
            return false;
        }

        if (AssistantAfterSalesGuide.isAfterSalesTopic(message)) {
            return text.matches(EXPLICIT_CATALOG_REQUEST);
        }

        if (text.matches(SEARCH_REQUEST)) {
            return true;
        }
        if (text.matches(GENERAL_EXPLANATION)) {
            return false;
        }
        return true;
    }

    public static boolean isExplicitCatalogRequest(String message) {
        if (message == null || message.isBlank()) {
            return false;
        }
        return cleanMessage(message).matches(EXPLICIT_CATALOG_REQUEST);
    }

    public static String plainReply(String reply) {
        return reply.replaceAll("(?m)^\\h*\\*\\h+", "- ").replace("*", "").trim();
    }

    public static boolean asksPersonalRecommendation(String message) {
        if (AssistantOrderLookupService.isOrderLookupRequest(message)) {
            return false;
        }
        if (AssistantAfterSalesGuide.isAfterSalesTopic(message)
                && !cleanMessage(message).matches(EXPLICIT_CATALOG_REQUEST)) {
            return false;
        }
        String text = AssistantSearchConstraints.normalize(message);
        boolean recommendation = text.matches("(?s).*\\b(goi y|de xuat|tu van)\\b.*");
        boolean personal = text.matches("(?s).*(phu hop(?: nhat)? (?:voi |cho )?(?:toi|minh)\\b"
                + "|(?:cho|voi) (?:toi|minh)\\b|so thich\\b|ca nhan\\b|lich su\\b|tuong tac\\b|toi (?:vua|da) xem\\b).*");
        boolean generalRequest = text.trim().matches("(?:goi y|de xuat|tu van) (?:cho )?(?:toi|minh)[!?.… ]*");
        if (!recommendation) {
            return false;
        }
        return personal || generalRequest;
    }

    public static boolean hasShoppingNeeds(String message) {
        AssistantSearchConstraints constraints = AssistantSearchConstraints.parse(message);
        if (constraints.minPrice() != null || constraints.maxPrice() != null || constraints.size() != null
                || constraints.color() != null || constraints.gender() != null) {
            return true;
        }
        String text = AssistantSearchConstraints.normalize(message);
        return text.matches("(?s).*\\b(di hoc|di lam|di choi|di bo|chay bo|tap gym|tap luyen|du lich"
                + "|the thao|canvas|sandal|sneaker|boot|em chan|nhe chan|thoang khi|chong truot)\\b.*");
    }

    public static boolean needsSemanticMatch(String query) {
        String text = AssistantSearchConstraints.normalize(query);
        text = text.replaceAll("(?:duoi|toi da|khong qua|ngan sach)\\s*\\d+(?:[.,]\\d+)*\\s*(?:trieu|tr|nghin|ngan|k|vnd|dong)?", " ");
        text = text.replaceAll("(?:size|co)\\s*\\d{2}(?:[.,]5)?", " ");
        text = text.replaceAll("(?:mau\\s+)?(?:den|trang|xanh|do|hong|vang|nau|xam|be)\\b", " ");
        text = text.replaceAll("\\b(?:goi y|de xuat|tu van|phu hop|so thich|ca nhan|lich su|tuong tac|san pham)\\b", " ");
        text = text.replaceAll("\\b(?:tim|giay|dep|doi|mau|gia|nam|nu|toi|minh|voi|cho|theo|cua|nhat|nhung|cac|mot|vai|ban|sole|nhe|nha|a)\\b", " ");
        return !text.replaceAll("[\\p{Punct}\\s…]+", "").isBlank();
    }

    private static String cleanMessage(String message) {
        String text = AssistantSearchConstraints.normalize(message).trim();
        text = text.replaceAll("[!?.…,]+", " ");
        text = text.replaceAll("\\s+", " ");
        return text.trim();
    }
}
