package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.AssistantChatResponse;
import iuh.fit.soleva.core.dto.AssistantImageSearchRequest;
import iuh.fit.soleva.core.repository.AssistantMemoryRepository;
import iuh.fit.soleva.infrastructure.ai.AssistantImageAnalyzer;
import iuh.fit.soleva.infrastructure.ai.CatalogImageMatcher;
import iuh.fit.soleva.infrastructure.storage.CatalogImageStorage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

import static iuh.fit.soleva.core.service.CheckoutPricingService.conflict;

@Service
public class AssistantImageSearchService {
    private final CatalogImageStorage images;
    private final AssistantImageAnalyzer analyzer;
    private final AssistantRetrievalService retrieval;
    private final AssistantMemoryRepository memory;
    private final CatalogImageMatcher matcher;
    private final AssistantCatalogReader catalog;

    public AssistantImageSearchService(CatalogImageStorage images, AssistantImageAnalyzer analyzer,
                                       AssistantRetrievalService retrieval, AssistantMemoryRepository memory) {
        this(images, analyzer, retrieval, memory, null, null);
    }

    @Autowired
    public AssistantImageSearchService(CatalogImageStorage images, AssistantImageAnalyzer analyzer,
                                       AssistantRetrievalService retrieval, AssistantMemoryRepository memory,
                                       CatalogImageMatcher matcher, AssistantCatalogReader catalog) {
        this.images = images;
        this.analyzer = analyzer;
        this.retrieval = retrieval;
        this.memory = memory;
        this.matcher = matcher;
        this.catalog = catalog;
    }

    public AssistantChatResponse search(AssistantImageSearchRequest request, long userId) {
        var snapshot = memory.load(userId, false);
        if (request.revision() != null && request.revision() != snapshot.revision()) {
            throw conflict("ASSISTANT_CHANGED", "Hội thoại đã thay đổi. Hãy tải lại hội thoại trước khi gửi tiếp.");
        }
        String caption = request.message() == null ? "" : request.message().trim();
        if (!caption.isEmpty()) {
            AssistantGuardrail.Decision captionDecision = AssistantGuardrail.evaluateInput(caption);
            if (captionDecision != AssistantGuardrail.Decision.ALLOW) {
                String activeSelectionId = snapshot.state().orderSelection() != null
                        ? snapshot.state().orderSelection().id() : null;
                var refusal = new AssistantChatResponse(
                        AssistantGuardrail.refusalFor(captionDecision), List.of(), "NOT_SEARCHED", null,
                        "NO_HISTORY", null, activeSelectionId, snapshot.revision() + 1);
                memory.save(userId, snapshot.revision(), snapshot.state().append(
                        "[Tìm giày bằng ảnh] " + caption, refusal, snapshot.state().latestProducts(),
                        snapshot.state().orderSelection(), snapshot.state().pendingDraftId()));
                return refusal;
            }
        }

        var validated = images.validateSearchImage(request.image());
        var hardConstraints = AssistantSearchConstraints.parse(caption);
        String question = "[Tìm giày bằng ảnh]" + (caption.isEmpty() ? "" : " " + caption);

        // Tier 1: 100% deterministic match against the shop's own product images.
        String unmetExactNotice = null;
        if (matcher != null && catalog != null) {
            var exact = matcher.findExactShopMatch(validated);
            if (exact.isPresent()) {
                var match = exact.get();
                var exactProducts = catalog.currentProductsPrioritizingColor(
                        match.productIds(), hardConstraints, match.colorName(), 4);
                if (!exactProducts.isEmpty()) {
                    String colorInfo = match.colorName() != null && !match.colorName().isBlank()
                            ? " (phối màu " + match.colorName() + ")" : "";
                    String confidence = match.exactBytes() ? "khớp 100% dữ liệu ảnh" : "hình ảnh tương đồng cao, chưa xác nhận đúng mẫu";
                    String reply = exactProducts.size() == 1
                            ? "Sole tìm được sản phẩm của cửa hàng (" + confidence + "): "
                                    + exactProducts.getFirst().name() + colorInfo
                                    + ". Bạn chọn màu và size còn hàng bên dưới để thêm vào giỏ hoặc đặt mua nhé."
                            : "Ảnh này có các sản phẩm trong cửa hàng SOLEVA với " + confidence + ". Dưới đây là các sản phẩm đang còn hàng để bạn chọn màu và size nhé.";
                    question += "\nSản phẩm từ đối chiếu ảnh (" + confidence + "): " + exactProducts.getFirst().name() + colorInfo;
                    var answer = new AssistantChatResponse(reply, exactProducts, "MATCHED", null,
                            "NO_HISTORY", null, null, snapshot.revision() + 1);
                    memory.save(userId, snapshot.revision(),
                            snapshot.state().append(question, answer, exactProducts, null, null));
                    return answer;
                }
                unmetExactNotice = (match.exactBytes() ? "Ảnh này trùng dữ liệu ảnh mẫu " : "Ảnh này có độ tương đồng cao với mẫu ") + match.productName()
                        + " của cửa hàng, nhưng hiện chưa còn biến thể khớp yêu cầu"
                        + (caption.isEmpty() ? "." : " \"" + caption + "\".");
            }
        }

        // Tier 2: Shop does not have this exact image (or exact model lacks requested size/budget) -> find closest similar shoes.
        Map<Long, Double> visualScores = matcher == null ? Map.of() : matcher.visualSimilarityByProduct(validated);
        AssistantImageAnalyzer.Description description = null;
        try {
            description = analyzer.describe(validated);
        } catch (CatalogException aiUnavailable) {
            // If external Vision AI (e.g. 9Router) is offline, fall back to direct visual + color matching when shop catalog images exist.
            if (matcher == null || catalog == null || visualScores.isEmpty()) {
                throw aiUnavailable;
            }
        }

        AssistantRetrievalService.Retrieval found;
        String reply;
        if (description == null) {
            var dominant = matcher.detectDominantColors(validated);
            String pLabel = displayColor(dominant.primaryColor());
            String sLabel = displayColor(dominant.secondaryColor());
            String colorSummary = pLabel == null ? "kiểu dáng và màu sắc trong ảnh"
                    : "tông màu " + pLabel + (sLabel != null ? " phối " + sLabel : "");
            question += "\nĐối chiếu hình ảnh trực tiếp (" + colorSummary + ")";
            var fallbackHints = new AssistantRetrievalService.VisualSearchHints(
                    hardConstraints.productType(), dominant.primaryColor(), dominant.secondaryColor(), List.of());
            found = retrieval.retrieveClosestForImage(
                    "Tìm giày dép tương tự " + colorSummary + (caption.isEmpty() ? "" : " " + caption),
                    hardConstraints, fallbackHints, visualScores);
            if (found == null) {
                found = retrieval.retrieve(caption, hardConstraints);
            }
            String prefix = unmetExactNotice != null ? unmetExactNotice + "\n" : "";
            reply = prefix + switch (found.status()) {
                case "MATCHED" -> "Shop hiện chưa có mẫu trùng khớp 100% (chưa phải xác nhận đúng mẫu trong ảnh); dựa trên "
                        + colorSummary + " và độ tương đồng hình ảnh, đây là những sản phẩm gần giống nhất đang còn hàng tại SOLEVA:";
                case "NO_MATCH" -> "Chưa tìm được sản phẩm phù hợp với ảnh và yêu cầu này. Bạn thử ảnh khác hoặc điều chỉnh yêu cầu nhé.";
                default -> "Hiện chưa kết nối được dữ liệu sản phẩm. Bạn thử gửi lại ảnh sau nhé.";
            };
        } else {
            String visual = Boolean.TRUE.equals(description.footwear()) && description.description() != null
                    ? AssistantTurnPolicy.plainReply(description.description().trim()) : "";
            if (!Boolean.TRUE.equals(description.footwear()) || visual.isBlank()) {
                found = new AssistantRetrievalService.Retrieval("NO_MATCH", List.of());
                reply = unmetExactNotice != null
                        ? unmetExactNotice + " Hiện cũng chưa tìm được mẫu thay thế phù hợp. Bạn thử đổi size hoặc điều chỉnh yêu cầu nhé."
                        : "Sole chưa nhận diện được giày dép trong ảnh này. Bạn gửi ảnh rõ hơn, chụp trọn đôi giày hoặc dép nhé.";
            } else {
                question += "\nĐặc điểm trong ảnh: " + visual;
                // Only the customer's caption may impose hard price/size/gender constraints.
                String query = "Tìm giày dép tương tự: " + visual + (caption.isEmpty() ? "" : "\nYêu cầu của khách: " + caption);
                var hints = AssistantRetrievalService.VisualSearchHints.from(
                        visual, description.productType(), description.primaryColor(), description.secondaryColor());
                found = retrieval.retrieveClosestForImage(query, hardConstraints, hints, visualScores);
                if (found == null) {
                    found = retrieval.retrieve(query, hardConstraints);
                }
                if (unmetExactNotice != null) {
                    reply = unmetExactNotice + "\n" + switch (found.status()) {
                        case "MATCHED" -> "Sole gợi ý các sản phẩm tương tự gần giống nhất đang còn hàng phù hợp yêu cầu của bạn:";
                        case "NO_MATCH" -> "Chưa tìm được mẫu tương tự nào khớp yêu cầu này. Bạn thử đổi size hoặc điều chỉnh ngân sách nhé.";
                        case "DISABLED" -> "Tra cứu catalog chưa được bật để gợi ý mẫu tương tự.";
                        default -> "Hiện chưa kết nối được dữ liệu sản phẩm để tìm mẫu thay thế.";
                    };
                } else {
                    reply = "Sole nhận diện: " + visual + "\n" + switch (found.status()) {
                        case "MATCHED" -> "Shop hiện chưa có mẫu trùng khớp 100% (chưa phải xác nhận đúng mẫu trong ảnh); đây là những sản phẩm tương tự gần giống nhất đang còn hàng tại SOLEVA. Bạn có thể bổ sung size hoặc ngân sách để chọn tiếp.";
                        case "NO_MATCH" -> "Chưa tìm được sản phẩm phù hợp với ảnh và yêu cầu này. Bạn thử ảnh khác hoặc điều chỉnh yêu cầu nhé.";
                        case "DISABLED" -> "Tra cứu catalog chưa được bật, nên Sole chưa thể tìm sản phẩm tương tự lúc này.";
                        default -> "Hiện chưa kết nối được dữ liệu sản phẩm. Bạn thử gửi lại ảnh sau nhé.";
                    };
                }
            }
        }
        var answer = new AssistantChatResponse(reply, found.products(), found.status(), null,
                "NO_HISTORY", null, null, snapshot.revision() + 1);
        // A new image starts a new product selection; old order drafts must not be confirmed for it.
        memory.save(userId, snapshot.revision(), snapshot.state().append(question, answer, found.products(), null, null));
        return answer;
    }

    private static String displayColor(String code) {
        if (code == null) return null;
        return switch (code) {
            case "trang" -> "trắng";
            case "den" -> "đen";
            case "xam" -> "xám";
            case "kem" -> "kem";
            case "nau" -> "nâu";
            case "do" -> "đỏ";
            case "cam" -> "cam";
            case "vang" -> "vàng";
            case "xanh la" -> "xanh lá";
            case "xanh navy" -> "xanh navy";
            case "xanh" -> "xanh dương";
            case "tim" -> "tím";
            case "hong" -> "hồng";
            default -> code;
        };
    }
}
