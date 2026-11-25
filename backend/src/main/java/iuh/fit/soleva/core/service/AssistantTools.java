package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.AssistantCartProposal;
import iuh.fit.soleva.core.dto.AssistantOrderSelection;
import iuh.fit.soleva.core.dto.AssistantProduct;
import iuh.fit.soleva.core.dto.AssistantComparison;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import java.util.Map;
import java.util.List;
import java.util.UUID;

public class AssistantTools {
    private static final int MAX_SEARCHES_PER_TURN = 3;
    private static final int MAX_QUERY_LENGTH = 2000;

    private final AssistantRetrievalService retrieval;
    private final AssistantCatalogReader catalog;
    private final List<Long> trackedIds;
    private String requiredQuery;
    private final boolean cartRequested;
    private AssistantRetrievalService.Retrieval latest;
    private AssistantCartProposal proposal;
    private int searchCount;
    private AssistantOrderSelection orderSelection;
    private final boolean orderRequested;
    private final Long referencedProductId;
    private List<String> comparisonContext = List.of();
    private AssistantComparison comparison;

    public AssistantTools(AssistantRetrievalService retrieval, AssistantCatalogReader catalog,
                          List<Long> trackedIds, boolean cartRequested, AssistantRetrievalService.Retrieval initial) {
        this(retrieval, catalog, trackedIds, cartRequested, initial, false, null);
    }

    public AssistantTools(AssistantRetrievalService retrieval, AssistantCatalogReader catalog,
                          List<Long> trackedIds, boolean cartRequested, AssistantRetrievalService.Retrieval initial,
                          boolean orderRequested, Long referencedProductId) {
        this.retrieval = retrieval;
        this.catalog = catalog;
        this.trackedIds = List.copyOf(trackedIds);
        this.cartRequested = cartRequested;
        this.latest = initial;
        this.orderRequested = orderRequested;
        this.referencedProductId = referencedProductId;
    }

    @Tool(description = "Tìm sản phẩm thật theo nhu cầu khách, có thể dùng sở thích từ lịch sử khi khách yêu cầu gợi ý cá nhân. Không thay đổi giỏ hàng.")
    public AssistantRetrievalService.Retrieval searchProducts(
            @ToolParam(description = "Nhu cầu tìm kiếm bằng tiếng Việt, gồm giá, màu, size nếu khách đã nêu") String query) {
        if (comparison != null) return latest;
        searchCount++;
        if (searchCount > MAX_SEARCHES_PER_TURN) {
            return latest;
        }
        if (query == null || query.length() > MAX_QUERY_LENGTH) {
            return latest;
        }

        var constraints = AssistantSearchConstraints.parse(query);
        if (requiredQuery != null) constraints = constraints.overrideWith(AssistantSearchConstraints.parse(requiredQuery));
        latest = retrieval.retrieve(query, trackedIds, constraints);
        return latest;
    }

    public void constrainSearch(String question) {
        requiredQuery = question;
    }

    @Tool(description = "Chuẩn bị thêm sản phẩm vào giỏ khi khách yêu cầu rõ ràng. Phải xác định đúng sản phẩm từ kết quả searchProducts, màu và size do khách chọn. Chưa thêm thật: frontend hiển thị nút xác nhận. Không được thông báo đã thêm hoặc đã đặt hàng.")
    public Map<String, Object> prepareCartAddition(long productId, String color, String size, int quantity) {
        if (!cartRequested) {
            return Map.of("status", "NOT_REQUESTED", "message", "Khách chưa yêu cầu thêm giỏ. Chỉ tư vấn.");
        }
        if (!knownProduct(productId)) {
            return Map.of("status", "UNKNOWN_PRODUCT", "message", "Cần tìm và xác định đúng sản phẩm trước.");
        }
        if (proposal != null) {
            return Map.of("status", "AWAITING_CONFIRMATION", "proposal", proposal);
        }
        if (color == null || size == null) {
            return Map.of("status", "MISSING_SELECTION", "message", "Hỏi khách màu và size.");
        }

        try {
            proposal = catalog.prepareCart(productId, color, size, quantity);
            return Map.of("status", "AWAITING_CONFIRMATION", "proposal", proposal);
        } catch (IllegalArgumentException exception) {
            return Map.of("status", "INVALID_SELECTION", "message", exception.getMessage());
        }
    }

    @Tool(description="Chuẩn bị mua một sản phẩm khi khách muốn mua/đặt/lấy đôi đã chọn. Dùng đúng ID trong kết quả tìm server gần nhất, màu/size khách đã chọn, số lượng mặc định 1. Chỉ trả lựa chọn để giao diện lấy thông tin nhận hàng và báo giá. KHÔNG tạo đơn hoặc xác nhận thay khách.")
    public Map<String, Object> prepareOrder(long productId, String color, String size, int quantity) {
        if (!orderRequested) {
            return Map.of("status", "NOT_REQUESTED", "message", "Khách chưa yêu cầu mua hàng.");
        }
        if (!knownProduct(productId)) {
            return Map.of("status", "UNKNOWN_PRODUCT", "message", "Dùng đúng sản phẩm và thứ tự kết quả tìm gần nhất do server lưu.");
        }
        if (orderSelection != null) {
            return Map.of("status", "AWAITING_DELIVERY", "selection", orderSelection);
        }
        if (color == null || size == null) {
            return Map.of("status", "MISSING_SELECTION", "message", "Hỏi lại màu và size khách muốn mua.");
        }

        try {
            AssistantCartProposal product = catalog.prepareCart(productId, color, size, quantity);
            String selectionId = UUID.randomUUID().toString();
            orderSelection = new AssistantOrderSelection(selectionId, product);

            return Map.of("status", "AWAITING_DELIVERY", "selection", orderSelection);
        } catch (IllegalArgumentException error) {
            return Map.of("status", "INVALID_SELECTION", "message", error.getMessage());
        }
    }

    public void comparisonContext(List<String> messages) { comparisonContext = List.copyOf(messages); }

    @Tool(description = "So sánh từ 2 đến 8 sản phẩm theo giá, chất liệu, mô tả, danh mục và màu/size còn hàng. "
            + "Dùng ID từ kết quả server hoặc tên/mã/slug đầy đủ khách nêu. "
            + "Gọi cả khi khách bổ sung nhu cầu để cập nhật nhóm đang so sánh. "
            + "Đọc questions để hỏi lại thông tin còn thiếu trước khi chốt gợi ý; "
            + "chỉ đề xuất mẫu có limitations rỗng và mô tả phù hợp nhu cầu.")
    public AssistantComparison compareProducts(
            @ToolParam(description = "Danh sách ID trong kết quả sản phẩm, giữ thứ tự khách chọn; rỗng nếu dùng tên") List<Long> productIds,
            @ToolParam(description = "Tên, mã hoặc slug đầy đủ khách muốn so sánh; rỗng nếu đã có ID") List<String> productNames) {
        comparison = new AssistantComparisonService(catalog).compare(productIds, productNames, comparisonContext);
        var cards = comparison.products().stream().map(AssistantComparison.Product::card).toList();
        latest = new AssistantRetrievalService.Retrieval(cards.isEmpty() ? "NO_MATCH" : "MATCHED", cards);
        return comparison;
    }

    public AssistantComparison comparison() {
        return comparison;
    }

    private boolean knownProduct(long productId) {
        if (referencedProductId != null && referencedProductId.longValue() != productId) {
            return false;
        }

        for (AssistantProduct product : latest.products()) {
            if (product.id().longValue() == productId) {
                return true;
            }
        }
        return false;
    }

    public AssistantRetrievalService.Retrieval latest() {
        return latest;
    }

    public AssistantCartProposal proposal() {
        return proposal;
    }

    public boolean searched() {
        return searchCount > 0 || comparison != null;
    }

    public AssistantOrderSelection orderSelection() {
        return orderSelection;
    }
}
