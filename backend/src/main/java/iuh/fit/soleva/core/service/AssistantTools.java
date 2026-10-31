package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.AssistantCartProposal;
import iuh.fit.soleva.core.dto.AssistantOrderSelection;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import java.util.Map;

/** One instance per request: no cross-user tool state or implicit purchases. */
public class AssistantTools {
    private final AssistantRetrievalService retrieval;
    private final AssistantCatalogReader catalog;
    private final String personalHint;
    private final boolean cartRequested;
    private AssistantRetrievalService.Retrieval latest;
    private AssistantCartProposal proposal;
    private int searchCount;
    private AssistantOrderSelection orderSelection;
    private final boolean orderRequested;
    private final Long referencedProductId;

    public AssistantTools(AssistantRetrievalService retrieval, AssistantCatalogReader catalog,
                          String personalHint, boolean cartRequested, AssistantRetrievalService.Retrieval initial) {
        this(retrieval,catalog,personalHint,cartRequested,initial,false,null);
    }

    public AssistantTools(AssistantRetrievalService retrieval, AssistantCatalogReader catalog,
                          String personalHint, boolean cartRequested, AssistantRetrievalService.Retrieval initial,
                          boolean orderRequested, Long referencedProductId) {
        this.retrieval = retrieval; this.catalog = catalog; this.personalHint = personalHint;
        this.cartRequested = cartRequested; this.latest = initial;
        this.orderRequested=orderRequested; this.referencedProductId=referencedProductId;
    }

    @Tool(description = "Tìm sản phẩm thật theo nhu cầu khách, có thể dùng sở thích từ lịch sử khi khách yêu cầu gợi ý cá nhân. Không thay đổi giỏ hàng.")
    public AssistantRetrievalService.Retrieval searchProducts(
            @ToolParam(description = "Nhu cầu tìm kiếm bằng tiếng Việt, gồm giá, màu, size nếu khách đã nêu") String query,
            @ToolParam(description = "Chỉ true khi khách muốn gợi ý theo sở thích/lịch sử; không ghi đè nhu cầu cụ thể") boolean personalized) {
        if (++searchCount > 3) return latest;
        if (query == null || query.length() > 2000) return latest;
        latest = retrieval.retrieve(query + (personalized && !personalHint.isBlank() ? "\nDanh mục quan tâm: " + personalHint : ""));
        return latest;
    }

    @Tool(description = "Chuẩn bị thêm sản phẩm vào giỏ khi khách yêu cầu rõ ràng. Phải xác định đúng sản phẩm từ kết quả searchProducts, màu và size do khách chọn. Chưa thêm thật: frontend hiển thị nút xác nhận. Không được thông báo đã thêm hoặc đã đặt hàng.")
    public Map<String, Object> prepareCartAddition(long productId, String color, String size, int quantity) {
        if (!cartRequested) return Map.of("status", "NOT_REQUESTED", "message", "Khách chưa yêu cầu thêm giỏ. Chỉ tư vấn.");
        if (!knownProduct(productId))
            return Map.of("status", "UNKNOWN_PRODUCT", "message", "Cần tìm và xác định đúng sản phẩm trước.");
        if (proposal != null) return Map.of("status", "AWAITING_CONFIRMATION", "proposal", proposal);
        if (color == null || size == null) return Map.of("status", "MISSING_SELECTION", "message", "Hỏi khách màu và size.");
        try {
            proposal = catalog.prepareCart(productId, color, size, quantity);
            return Map.of("status", "AWAITING_CONFIRMATION", "proposal", proposal);
        } catch (IllegalArgumentException exception) {
            return Map.of("status", "INVALID_SELECTION", "message", exception.getMessage());
        }
    }

    public AssistantRetrievalService.Retrieval latest() { return latest; }
    public AssistantCartProposal proposal() { return proposal; }
    public boolean searched() { return searchCount>0; }
    public AssistantOrderSelection orderSelection() { return orderSelection; }

    private boolean knownProduct(long id) {
        return (referencedProductId==null || referencedProductId==id)
                && latest.products().stream().anyMatch(p -> p.id()==id);
    }

    @Tool(description="Chuẩn bị mua một sản phẩm khi khách muốn mua/đặt/lấy đôi đã chọn. Dùng đúng ID trong kết quả tìm server gần nhất, màu/size khách đã chọn, số lượng mặc định 1. Chỉ trả lựa chọn để giao diện lấy thông tin nhận hàng và báo giá. KHÔNG tạo đơn hoặc xác nhận thay khách.")
    public Map<String,Object> prepareOrder(long productId, String color, String size, int quantity) {
        if (!orderRequested) return Map.of("status","NOT_REQUESTED","message","Khách chưa yêu cầu mua hàng.");
        if (!knownProduct(productId)) return Map.of("status","UNKNOWN_PRODUCT","message","Dùng đúng sản phẩm và thứ tự kết quả tìm gần nhất do server lưu.");
        if (orderSelection!=null) return Map.of("status","AWAITING_DELIVERY","selection",orderSelection);
        if (color==null || size==null) return Map.of("status","MISSING_SELECTION","message","Hỏi lại màu và size khách muốn mua.");
        try {
            var product=catalog.prepareCart(productId,color,size,quantity);
            orderSelection=new AssistantOrderSelection(java.util.UUID.randomUUID().toString(),product);
            return Map.of("status","AWAITING_DELIVERY","selection",orderSelection);
        } catch (IllegalArgumentException error) {
            return Map.of("status","INVALID_SELECTION","message",error.getMessage());
        }
    }
}
