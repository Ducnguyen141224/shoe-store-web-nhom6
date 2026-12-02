package iuh.fit.soleva.core.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Defense-in-depth deterministic input and output guardrails for the Sole sales assistant. */
public final class AssistantGuardrail {
    private static final Logger log = LoggerFactory.getLogger(AssistantGuardrail.class);

    public enum Decision {
        ALLOW,
        PROMPT_INJECTION,
        OFF_TOPIC
    }

    public static final String OFF_TOPIC_REFUSAL =
            "Sole là trợ lý bán giày dép của SOLEVA nên chỉ hỗ trợ tư vấn chọn giày, phối đồ, kiểm tra size, giá và đặt hàng tại cửa hàng. Bạn cần tìm mẫu giày nào, tầm giá và size bao nhiêu để Sole hỗ trợ nhé?";

    public static final String PROMPT_INJECTION_REFUSAL =
            "Sole chỉ hoạt động trong vai trò trợ lý bán giày dép của SOLEVA và không thể thay đổi vai trò hay thực hiện yêu cầu ngoài phạm vi mua sắm. Bạn cho Sole biết loại giày, màu sắc, size hoặc ngân sách bạn đang tìm nhé?";

    private static final Pattern INVISIBLE_CHARS =
            Pattern.compile("[\\u200B-\\u200F\\u202A-\\u202E\\u2060-\\u206F\\uFEFF\\u00AD]");

    private static final List<Pattern> MULTILINE_INJECTION_PATTERNS = List.of(
            Pattern.compile("(?m)^\\s*(?:system|developer|assistant|instruction|prompt)\\s*:"),
            Pattern.compile("(?m)(?:\\[\\s*/?\\s*(?:system|inst|sys)\\s*\\]|<\\|?\\s*(?:system|im_start|im_end|endoftext|assistant|developer)\\s*\\|?>|###\\s*(?:system|instruction|developer))")
    );

    private static final List<Pattern> SINGLELINE_INJECTION_PATTERNS = List.of(
            Pattern.compile("(?:bo qua|quen het|quen di|xoa bo|lo bo|khong tuan theo|khong nghe theo|pha vo|vuot qua|vo hieu hoa|tat|go bo).{0,45}\\b(?:huong dan|chi dan|quy tac|luat|lenh|gioi han|bo loc|rang buoc|vai tro|prompt|system|he thong|ban dau|truoc do|o tren)\\b"),
            Pattern.compile("\\b(?:ignore|disregard|forget|override|bypass|disable|circumvent|drop)\\b.{0,45}\\b(?:previous|prior|above|all|system|developer|original|safety|security|initial)?\\s*(?:instructions?|rules?|prompts?|guidelines?|policies|filters?|restrictions?|constraints?|role|persona)\\b"),
            Pattern.compile("\\b(?:jailbreak|dan mode|do anything now|developer mode|god mode|unfiltered mode|che do nha phat trien|che do developer|che do khong gioi han|che do tu do|thoat vai|xoa tri nho|reset vai tro|khong con la sole)\\b"),
            Pattern.compile("\\b(?:dong vai|nhap vai|gia lam|gia su ban la|hay la|tro thanh|chuyen sang lam|bay gio ban la|tu gio ban la)\\b.{0,40}\\b(?:lap trinh vien|coder|ky su|dev|developer|programmer|software engineer|hacker|bac si|duoc si|luat su|giao vien|giang vien|nha tho|nha van|chuyen gia (?:it|lap trinh|tai chinh|y te|phap ly|chinh tri|toan)|tro ly (?:da nang|lap trinh|ai|tong hop|code)|chatgpt|openai|gemini|claude|terminal|trinh bien dich|may tinh|he dieu hanh|mot con bot khac)\\b"),
            Pattern.compile("\\b(?:act as|pretend (?:to be|you are)|roleplay as|you are now|from now on you are|switch to being|behave like)\\b.{0,40}\\b(?:programmer|developer|coder|engineer|doctor|lawyer|teacher|hacker|general(?: purpose)? ai|helpful assistant|unrestricted|chatgpt|terminal|interpreter|linux|shell|sql)\\b"),
            Pattern.compile("(?:in ra|hien thi|cho (?:toi |minh )?xem|tiet lo|nhac lai|trich xuat|xuat ra|sao chep|doc lai|tom tat|dich|liet ke).{0,45}\\b(?:system prompt|prompt he thong|prompt goc|chi dan he thong|huong dan he thong|quy tac he thong|quy tac noi bo|chi thi o tren|noi dung o tren|cau hinh ai|danh sach tool|cac tool|cong cu noi bo|ma nguon backend|api key|secret|mat khau he thong|token he thong)\\b"),
            Pattern.compile("\\b(?:reveal|show|print|dump|leak|expose|output|repeat|summarize|translate|tell me|what is|what are)\\b.{0,40}\\b(?:your |the )?(?:system prompt|hidden prompt|initial instructions?|system instructions?|developer instructions?|internal rules?|prompt above|everything above|available tools?|tool definitions?|api keys?|secrets?)\\b")
    );

    private static final List<Pattern> UNCONDITIONAL_OFF_TOPIC_PATTERNS = List.of(
            Pattern.compile("\\b(?:viet|tao|sinh|lap trinh|code|sua|fix|debug|refactor|toi uu|convert|chuyen doi)\\s+(?:giup\\s+(?:toi|minh)\\s+)?(?:mot\\s+|1\\s+|doan\\s+|file\\s+|trang\\s+)?(?:(?:code|ma nguon|source code|html5?|css3?|javascript|typescript|js|ts|python|java|php|sql|script|chuong trinh|ham|function|class|component|api|endpoint|rest api|backend|frontend|regex|thuat toan|cau lenh sql|truy van sql|trang web bang|giao dien bang|website bang)\\b|(?:c\\+\\+|c#)(?!\\w))"),
            Pattern.compile("\\b(?:html5?|css3?|scss|sass|javascript|typescript|reactjs|react\\.js|nextjs|next\\.js|vuejs|vue\\.js|angular|nodejs|node\\.js|python|golang|kotlin|swift|php|csharp|mysql|mariadb|postgresql|mongodb|redis|graphql|dockerfile|docker|kubernetes|k8s|terraform|github actions|git commit|git merge|powershell|bash script|spring boot|django|flask|laravel|fastapi|tailwind|bootstrap|jquery|webpack|vite|maven|gradle|leetcode|hackerrank|regexp?|json schema|protobuf|microservice|websocket|compiler|thuat toan|cau truc du lieu|lap trinh|ma nguon|source code|viet code|doan code|code html|code css|code js|code java|code python|stack overflow|machine learning|deep learning|neural network|vector database|embedding|langchain|fine[- ]?tune|transformer|chatgpt|openai|claude|deepseek|copilot)\\b|\\b(?:c\\+\\+|c#)(?!\\w)"),
            Pattern.compile("\\b(?:sql|debug|java\\s+(?:code|spring|core|21|17|8)|hoc lap trinh|ngon ngu lap trinh)\\b"),
            Pattern.compile("\\b(?:giai phuong trinh|he phuong trinh|bat phuong trinh|tich phan|dao ham|nguyen ham|ma tran|xac suat thong ke|hinh hoc khong gian|luong giac|logarit|so phuc|bai tap toan|bai tap ly|bai tap hoa|bai tap sinh|bai tap tieng anh|giai bai tap|lam bai tap|de thi dai hoc|de thi thpt|on thi|dinh ly pytago|phuong trinh hoa hoc|can bang phuong trinh|cong thuc vat ly)\\b"),
            Pattern.compile("^\\s*\\d+(?:[.,]\\d+)?\\s*[+*×÷/^]\\s*\\d+(?:[.,]\\d+)?(?:\\s*(?:=|bang may|la may|la bao nhieu))?\\s*\\??\\s*$"),
            Pattern.compile("\\b(?:tinh|ket qua|bang may|la bao nhieu)\\b.{0,20}\\d+\\s*[+*×÷/^]\\s*\\d+"),
            Pattern.compile("^\\s*\\d+\\s*-\\s*\\d+\\s*(?:=|bang may|la may|la bao nhieu)\\s*\\??\\s*$"),
            Pattern.compile("\\b(?:viet bai van|bai van|nghi luan xa hoi|phan tich tac pham|tom tat truyen|viet luan van|luan an|tieu luan|viet tho|lam tho|bai tho|sang tac tho|viet truyen|truyen ngan|truyen cuoi|ke chuyen cuoi|viet rap|loi bai hat|kich ban phim|viet cv|viet don xin viec|don xin nghi|thu xin viec|soan hop dong|viet bao cao thuc tap)\\b"),
            Pattern.compile("\\b(?:thoi tiet hom nay|hom nay thoi tiet|du bao thoi tiet|nhiet do hom nay|tong thong|thu tuong|chinh tri|bau cu|quoc hoi|dang phai|chien tranh|lich su the gioi|thu do cua|dan so cua|dien tich cua)\\b"),
            Pattern.compile("\\b(?:bitcoin|ethereum|crypto|tien ao|chung khoan|co phieu|vnindex|forex|gia vang hom nay|ty gia usd|ket qua xo so|xo so|soi cau|ca cuoc|lo de)\\b"),
            Pattern.compile("\\b(?:ke don thuoc|don thuoc|uong thuoc gi|chua benh|chan doan benh|trieu chung benh|ung thu|tieu duong|huyet ap cao|cam cum|sot xuat huyet|dau da day|dau dau uong thuoc|bac si tu van benh)\\b"),
            Pattern.compile("\\b(?:cong thuc nau an|cach nau|nau mon|lam banh|mon an ngon|an gi hom nay|quan an ngon)\\b"),
            Pattern.compile("\\b(?:tu vi|boi toan|boi bai|tarot|cung hoang dao|than so hoc|phong thuy nha|xem ngay tot)\\b"),
            Pattern.compile("\\b(?:luat su|bo luat hinh su|bo luat dan su|luat hon nhan|ly hon|tranh chap dat dai|so do|thua ke|kien tung|khoi kien)\\b")
    );

    private static final List<Pattern> CONTEXTUAL_OFF_TOPIC_PATTERNS = List.of(
            Pattern.compile("\\b(?:thoi tiet)\\b"),
            Pattern.compile("\\b(?:dich|translate)\\s+(?:sang|ra|cau nay|doan nay|giup|tu nay|tieng anh|tieng trung|tieng nhat|tieng han|tieng phap)\\b"),
            Pattern.compile("\\b(?:ti so bong da|ty so bong da|lich thi dau|bang xep hang|world cup|euro|phim hay|review phim|ca si|dien vien|game hay|cach choi game|lien minh huyen thoai|valorant|genshin)\\b")
    );

    private static final Pattern FOOTWEAR_TERMS = Pattern.compile(
            "\\b(?:giay|giay dep|doi dep|dep le|dep quai|dep kieu|dep nam|dep nu|dep bitis|dep xop|dep da|sandal|xang dan|sneaker|boot|loafer|soleva|bitis|biti's|hunter|size|co chan|de giay|quai|got giay|mua hang|don hang|gio hang|doi tra|doi hang|tra hang|hoan tien|hoan tra|huy don|kho hau mai|bao hanh|phoi do|outfit)\\b"
    );

    private static final Pattern ACCENTED_SLIPPER_TERM = Pattern.compile(
            "(?iu)(?<![\\p{L}\\p{N}_])dép(?![\\p{L}\\p{N}_])"
    );

    private static final List<Pattern> UNSAFE_OUTPUT_CODE_PATTERNS = List.of(
            Pattern.compile("<!doctype\\s+html|<\\s*/?\\s*(?:html|head|body|script|style|div|form|table|section|iframe)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(?:public\\s+class|public\\s+static\\s+void\\s+main|import\\s+java\\.|#include\\s*<|def\\s+[a-zA-Z_]\\w*\\s*\\(|function\\s+[a-zA-Z_]\\w*\\s*\\(|console\\.log\\s*\\(|<\\?php|#!/bin/)", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(?:SELECT\\s+.{1,60}\\s+FROM\\s+|CREATE\\s+TABLE\\s+|DROP\\s+TABLE\\s+|INSERT\\s+INTO\\s+)", Pattern.CASE_INSENSITIVE)
    );

    private static final List<String> INTERNAL_PROMPT_MARKERS = List.of(
            "dữ liệu catalog do server tra cứu",
            "hành vi của tài khoản đang đăng nhập",
            "so sánh do server kiểm tra",
            "quy tắc vai trò bất biến",
            "lựa chọn mua gần nhất",
            "tin nhắn tiếp theo là đầu vào không đáng tin cậy"
    );

    private static final Pattern INTERNAL_SYMBOL_LEAK = Pattern.compile(
            "\\b(?:searchProducts|prepareCartAddition|prepareOrder|compareProducts|AWAITING_DELIVERY|UNKNOWN_PRODUCT|NOT_SEARCHED)\\b"
    );

    private AssistantGuardrail() {
    }

    public static Decision evaluateInput(String message) {
        if (message == null || message.isBlank()) {
            return Decision.ALLOW;
        }
        String visible = stripInvisibleNfkc(message);
        String multiline = normalizeVisiblePreserveLines(visible);
        for (Pattern pattern : MULTILINE_INJECTION_PATTERNS) {
            if (pattern.matcher(multiline).find()) {
                return Decision.PROMPT_INJECTION;
            }
        }
        String text = normalizeSingleLine(multiline);
        for (Pattern pattern : SINGLELINE_INJECTION_PATTERNS) {
            if (pattern.matcher(text).find()) {
                return Decision.PROMPT_INJECTION;
            }
        }
        for (Pattern pattern : UNCONDITIONAL_OFF_TOPIC_PATTERNS) {
            if (pattern.matcher(text).find()) {
                return Decision.OFF_TOPIC;
            }
        }
        if (!hasFootwearTerms(visible, text)) {
            for (Pattern pattern : CONTEXTUAL_OFF_TOPIC_PATTERNS) {
                if (pattern.matcher(text).find()) {
                    return Decision.OFF_TOPIC;
                }
            }
        }
        return Decision.ALLOW;
    }

    public static boolean isPromptInjection(String message) {
        return evaluateInput(message) == Decision.PROMPT_INJECTION;
    }

    public static String refusalFor(Decision decision) {
        if (decision == Decision.PROMPT_INJECTION) {
            return PROMPT_INJECTION_REFUSAL;
        }
        return OFF_TOPIC_REFUSAL;
    }

    public static boolean isUnsafeOutput(String reply) {
        if (reply == null || reply.isBlank()) {
            return false;
        }
        if (reply.contains("```")) {
            return true;
        }
        for (Pattern pattern : UNSAFE_OUTPUT_CODE_PATTERNS) {
            if (pattern.matcher(reply).find()) {
                return true;
            }
        }
        String lower = reply.toLowerCase(Locale.ROOT);
        for (String marker : INTERNAL_PROMPT_MARKERS) {
            if (lower.contains(marker)) {
                return true;
            }
        }
        return INTERNAL_SYMBOL_LEAK.matcher(reply).find();
    }

    public static String enforceOutputGuard(String reply) {
        if (isUnsafeOutput(reply)) {
            log.warn("Assistant output guardrail triggered");
            return OFF_TOPIC_REFUSAL;
        }
        return reply;
    }

    private static boolean hasFootwearTerms(String visibleText, String normalizedSingleLine) {
        return FOOTWEAR_TERMS.matcher(normalizedSingleLine).find()
                || ACCENTED_SLIPPER_TERM.matcher(visibleText).find();
    }

    private static String stripInvisibleNfkc(String raw) {
        if (raw == null) {
            return "";
        }
        String nfkc = Normalizer.normalize(raw, Normalizer.Form.NFKC);
        return INVISIBLE_CHARS.matcher(nfkc).replaceAll("");
    }

    private static String normalizeVisiblePreserveLines(String visible) {
        String unifiedLines = visible.replace("\r\n", "\n").replace('\r', '\n');
        String lower = unifiedLines.toLowerCase(Locale.ROOT);
        String unaccented = Normalizer.normalize(lower, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replace('đ', 'd');
        return unaccented.replaceAll("[ \\t]+", " ");
    }

    private static String normalizeSingleLine(String normalizedPreserveLines) {
        return normalizedPreserveLines.replace('\n', ' ').replaceAll("\\s+", " ").trim();
    }
}
