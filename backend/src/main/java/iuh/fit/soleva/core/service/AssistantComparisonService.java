package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.AssistantComparison;
import iuh.fit.soleva.core.dto.AssistantProduct;

import java.math.BigDecimal;
import java.util.*;
import java.util.regex.Pattern;

/** Request-scoped comparison orchestration. Facts always come from the live catalog reader. */
public class AssistantComparisonService {
    public static final int MAX_PRODUCTS = 8;
    private static final Pattern PURPOSE = Pattern.compile(
            "\\b(di hoc|di lam|di choi|di bo|chay bo|tap gym|tap luyen|du lich|dao pho|choi the thao"
                    + "|choi cau long|choi bong ro|choi tennis|da bong|leo nui|di tiec|du tiec|dam cuoi|dung lau|dung nhieu)\\b");
    private static final Pattern DAILY_USE = Pattern.compile("\\b(?:hang|thuong) ngay\\b");
    private static final List<String> ORDINALS = List.of(
            "dau tien|thu nhat|so 1|thu 1", "thu hai|so 2|thu 2", "thu ba|so 3|thu 3",
            "thu tu|so 4|thu 4", "thu nam|so 5|thu 5", "thu sau|so 6|thu 6",
            "thu bay|so 7|thu 7", "thu tam|so 8|thu 8");
    private final AssistantCatalogReader catalog;

    public AssistantComparisonService(AssistantCatalogReader catalog) {
        this.catalog = catalog;
    }

    public AssistantComparison compare(List<Long> productIds, List<String> productNames, List<String> userMessages) {
        var needs = needs(userMessages);
        var questions = new ArrayList<String>();
        var notices = new ArrayList<String>();
        var ids = new LinkedHashSet<Long>();
        var names = productNames == null ? List.<String>of() : productNames;
        if ((productIds != null && productIds.size() > MAX_PRODUCTS) || names.size() > MAX_PRODUCTS) {
            return new AssistantComparison(List.of(), needs,
                    List.of("Bạn chọn tối đa " + MAX_PRODUCTS + " sản phẩm mỗi lần để Sole so sánh rõ hơn nhé."), List.of());
        }
        if (productIds != null) productIds.stream().filter(Objects::nonNull).filter(id -> id > 0).forEach(ids::add);
        for (var name : names) {
            if (name == null || name.isBlank() || name.length() > 200) {
                questions.add("Bạn gửi tên đầy đủ hoặc mã sản phẩm muốn so sánh nhé.");
                continue;
            }
            var matches = catalog.comparisonIds(name);
            if (matches.size() == 1) ids.add(matches.getFirst());
            else questions.add(matches.isEmpty()
                    ? "Sole chưa tìm được sản phẩm đang bán có tên hoặc mã “" + name + "”. Bạn kiểm tra lại giúp Sole nhé."
                    : "Có nhiều sản phẩm cùng tên “" + name + "”. Bạn gửi mã hoặc liên kết sản phẩm để chọn đúng nhé.");
        }
        if (ids.size() > MAX_PRODUCTS) {
            return new AssistantComparison(List.of(), needs,
                    List.of("Bạn chọn tối đa " + MAX_PRODUCTS + " sản phẩm mỗi lần nhé."), List.of());
        }
        var facts = catalog.comparisonProducts(List.copyOf(ids));
        if (facts.size() < ids.size()) notices.add("Một số sản phẩm đã ngừng bán hoặc không còn hiển thị trong catalog.");
        if (facts.size() < 2) questions.add("Bạn chọn ít nhất hai sản phẩm đang hiển thị hoặc gửi tên các mẫu muốn so sánh nhé.");
        if (needs.purpose() == null) questions.add("Bạn chủ yếu dùng giày để đi học, đi làm, đi bộ hay hoạt động nào khác?");
        if (needs.maxPrice() == null && !unlimitedBudget(userMessages))
            questions.add("Ngân sách tối đa cho một đôi của bạn khoảng bao nhiêu? Bạn cũng có thể chọn không giới hạn ngân sách.");
        var products = facts.stream().map(product -> product.withLimitations(limitations(product, needs))).toList();
        if (products.size() >= 2 && products.stream().noneMatch(product -> product.limitations().isEmpty()))
            notices.add("Các mẫu hiện tại đều có điều kiện chưa đáp ứng. Bạn muốn điều chỉnh yêu cầu hay tìm thêm sản phẩm khác?");
        return new AssistantComparison(products, needs, List.copyOf(new LinkedHashSet<>(questions)), List.copyOf(notices));
    }

    private static List<String> limitations(AssistantComparison.Product product, AssistantComparison.Needs needs) {
        var reasons = new ArrayList<String>();
        if (product.price() == null || product.price().signum() <= 0) reasons.add("Chưa có giá bán hợp lệ");
        else if (needs.maxPrice() != null && product.price().compareTo(needs.maxPrice()) > 0) reasons.add("Vượt ngân sách");
        if (needs.gender() != null && !"Unisex".equals(product.gender()) && !needs.gender().equals(product.gender()))
            reasons.add("Chưa phù hợp đối tượng đã chọn");
        if (product.variants().isEmpty()) reasons.add("Hiện hết hàng");
        else {
            var constraints = new AssistantSearchConstraints(null, needs.size(), needs.color(), null);
            if (product.variants().stream().noneMatch(v -> constraints.matchesVariant(v.color(), v.size())))
                reasons.add("Không còn tổ hợp màu và size đáp ứng yêu cầu");
        }
        return List.copyOf(reasons);
    }

    public static AssistantComparison.Needs needs(List<String> messages) {
        String purpose = null, color = null, size = null, gender = null;
        BigDecimal budget = null;
        for (var message : messages) {
            String normalized = AssistantSearchConstraints.normalize(message);
            var parsed = AssistantSearchConstraints.parse(constraintText(normalized));
            if (parsed.maxPrice() != null) budget = parsed.maxPrice();
            if (parsed.color() != null) color = parsed.color();
            if (parsed.size() != null) size = parsed.size();
            var genderMatch = Pattern.compile("\\b(?:giay|cho|danh cho|doi tuong|gioi tinh|la)\\s+(nam|nu)\\b").matcher(normalized);
            while (genderMatch.find()) gender = "nam".equals(genderMatch.group(1)) ? "Nam" : "Nữ";
            if (normalized.matches("(?s).*(khong gioi han|khong han che|bat ky) ngan sach.*")) budget = null;
            if (normalized.matches("(?s).*(mau nao cung duoc|khong yeu cau mau|khong can mau).*")) color = null;
            if (normalized.matches("(?s).*(khong yeu cau size|khong can size).*")) size = null;
            var matcher = PURPOSE.matcher(normalized);
            boolean specificPurpose = false;
            while (matcher.find()) {
                String prefix = normalized.substring(Math.max(0, matcher.start() - 12), matcher.start());
                if (!prefix.matches("(?s).*\\b(khong|khong phai|chang)\\s*$")) {
                    purpose = matcher.group();
                    specificPurpose = true;
                }
            }
            if (!specificPurpose && DAILY_USE.matcher(normalized).find()
                    && !normalized.matches("(?s).*\\bkhong (?:di |dung |mang |su dung )?(?:hang|thuong) ngay\\b.*"))
                purpose = "di hang ngay";
            // Keep other explicitly stated uses as user text instead of inventing a known category.
            var customPurpose = Pattern.compile("(?:mục đích|nhu cầu|sử dụng để|dùng để|giày để|mua để|muc dich|nhu cau|dung de|giay de|mua de)\\s+([^,;.?!]+)",
                    Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE).matcher(message);
            while (customPurpose.find()) {
                String value = customPurpose.group(1).replaceAll("(?iu)\\s+(?:với|ngân sách|dưới|size|màu|voi|ngan sach|duoi|mau)\\b.*$", "").trim();
                if (!value.isBlank() && !value.matches(".*\\d.*")) purpose = value;
            }
        }
        return new AssistantComparison.Needs(purpose, budget, color, size, gender, unlimitedBudget(messages));
    }

    private static String constraintText(String text) {
        String normalized = text.replaceAll("\\b(tam|khoang)\\s+(?=\\d)", "ngan sach ").trim();
        // Currency units distinguish a short budget answer from sizes and product ordinals.
        normalized = normalized.replaceAll("(?<![\\w.,])(?=\\d+(?:[.,]\\d+)*\\s*(?:trieu|tr|nghin|ngan|k|vnd|dong)\\b)", "ngan sach ");
        if (normalized.matches("\\d+(?:[.,]\\d+)*\\s*(trieu|tr|nghin|ngan|k|vnd|dong)"))
            return "ngan sach " + normalized;
        if (normalized.matches("\\d{4,9}")) return "ngan sach " + normalized;
        return normalized;
    }

    private static boolean unlimitedBudget(List<String> messages) {
        boolean unlimited = false;
        for (var message : messages) {
            String text = AssistantSearchConstraints.normalize(message);
            if (AssistantSearchConstraints.parse(constraintText(text)).maxPrice() != null) unlimited = false;
            if (text.matches("(?s).*(khong gioi han|khong han che|bat ky) ngan sach.*")) unlimited = true;
        }
        return unlimited;
    }

    public static boolean requested(String text) {
        return AssistantSearchConstraints.normalize(text).matches("(?s).*\\b(so sanh|doi chieu|compare)\\b.*");
    }

    public static boolean followsUp(String text) {
        String normalized = AssistantSearchConstraints.normalize(text);
        if (normalized.matches("(?s).*\\b(tim|cho xem|liet ke)\\b.*")) return false;
        var stated = needs(List.of(text));
        return AssistantTurnPolicy.hasShoppingNeeds(text) || stated.purpose() != null || stated.maxPrice() != null || stated.unlimitedBudget()
                || normalized.matches("(?s).*(ngan sach|trieu|\\d+\\s*(tr|k)\\b|phu hop|nen chon|doi nao|mau nao|chon giup|chon cho|chon mot"
                    + "|uu tien|tiet kiem|re nhat|re hon|gia thap|gon nhe|kieu dang|chat lieu).*" );
    }

    public static List<Long> references(String text, List<AssistantProduct> products) {
        String normalized = AssistantSearchConstraints.normalize(text);
        String remainder = normalized;
        var result = new LinkedHashSet<Long>();
        for (int i = 0; i < products.size(); i++) {
            var product = products.get(i);
            boolean ordinal = i < ORDINALS.size()
                    && Pattern.compile("\\b(?:" + ORDINALS.get(i) + ")\\b").matcher(normalized).find();
            String name = AssistantSearchConstraints.normalize(product.name());
            if (ordinal || normalized.contains(name)) result.add(product.id());
            remainder = remainder.replace(name, " ");
        }
        // Only resolve a complete, unambiguous reference locally. Mixed old/new names go to the model's name resolver.
        for (int i = 0; i < ORDINALS.size(); i++) {
            if (i >= products.size() && Pattern.compile("\\b(?:" + ORDINALS.get(i) + ")\\b").matcher(normalized).find()) return List.of();
            remainder = remainder.replaceAll("\\b(?:" + ORDINALS.get(i) + ")\\b", " ");
        }
        remainder = remainder.replaceAll("\\b(?:so sanh|doi chieu|compare|tat ca|san pham|nhung|cac|doi|mau|nay|do|tren|vua|duoc|goi y|hien thi|giup|minh|toi|ban|sole|va|voi|nhe|nha|a)\\b", " ")
                .replaceAll("[\\p{Punct}\\s]+", "").trim();
        if (!remainder.isEmpty()) return List.of();
        if (result.isEmpty() && normalized.matches("(?s).*(tat ca|cac doi|cac mau|nhung doi|nhung mau|cac san pham|nhung san pham).*"))
            products.forEach(product -> result.add(product.id()));
        return List.copyOf(result);
    }
}
