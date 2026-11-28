package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.AssistantChatResponse;
import iuh.fit.soleva.core.dto.AssistantImageSearchRequest;
import iuh.fit.soleva.core.repository.AssistantMemoryRepository;
import iuh.fit.soleva.infrastructure.ai.AssistantImageAnalyzer;
import iuh.fit.soleva.infrastructure.storage.CatalogImageStorage;
import org.springframework.stereotype.Service;

import java.util.List;

import static iuh.fit.soleva.core.service.CheckoutPricingService.conflict;

@Service
public class AssistantImageSearchService {
    private final CatalogImageStorage images;
    private final AssistantImageAnalyzer analyzer;
    private final AssistantRetrievalService retrieval;
    private final AssistantMemoryRepository memory;

    public AssistantImageSearchService(CatalogImageStorage images, AssistantImageAnalyzer analyzer,
                                       AssistantRetrievalService retrieval, AssistantMemoryRepository memory) {
        this.images = images;
        this.analyzer = analyzer;
        this.retrieval = retrieval;
        this.memory = memory;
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
        var description = analyzer.describe(images.validateSearchImage(request.image()));
        String question = "[Tìm giày bằng ảnh]" + (caption.isEmpty() ? "" : " " + caption);
        AssistantRetrievalService.Retrieval found;
        String reply;
        String visual = Boolean.TRUE.equals(description.footwear()) && description.description() != null
                ? AssistantTurnPolicy.plainReply(description.description().trim()) : "";
        if (!Boolean.TRUE.equals(description.footwear()) || visual.isBlank()) {
            found = new AssistantRetrievalService.Retrieval("NO_MATCH", List.of());
            reply = "Sole chưa nhận diện được giày dép trong ảnh này. Bạn gửi ảnh rõ hơn, chụp trọn đôi giày hoặc dép nhé.";
        } else {
            question += "\nĐặc điểm trong ảnh: " + visual;
            // Only the customer's caption may impose hard price/size/gender constraints.
            String query = "Tìm giày dép tương tự: " + visual + (caption.isEmpty() ? "" : "\nYêu cầu của khách: " + caption);
            found = retrieval.retrieve(query, AssistantSearchConstraints.parse(caption));
            reply = "Sole nhận diện: " + visual + "\n" + switch (found.status()) {
                case "MATCHED" -> "Đây là những sản phẩm có đặc điểm tương tự trong cửa hàng, chưa phải xác nhận đúng mẫu trong ảnh. Bạn có thể bổ sung size hoặc ngân sách để chọn tiếp.";
                case "NO_MATCH" -> "Chưa tìm được sản phẩm phù hợp với ảnh và yêu cầu này. Bạn thử ảnh khác hoặc điều chỉnh yêu cầu nhé.";
                case "DISABLED" -> "Tra cứu catalog chưa được bật, nên Sole chưa thể tìm sản phẩm tương tự lúc này.";
                default -> "Hiện chưa kết nối được dữ liệu sản phẩm. Bạn thử gửi lại ảnh sau nhé.";
            };
        }
        var answer = new AssistantChatResponse(reply, found.products(), found.status(), null,
                "NO_HISTORY", null, null, snapshot.revision() + 1);
        // A new image starts a new product selection; old order drafts must not be confirmed for it.
        memory.save(userId, snapshot.revision(), snapshot.state().append(question, answer, found.products(), null, null));
        return answer;
    }
}
