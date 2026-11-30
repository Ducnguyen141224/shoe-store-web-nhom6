package iuh.fit.soleva.core.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public record DashboardAfterSalesResponse(
        long cancelledOrders, RequestCounts exchanges, RequestCounts returns,
        BigDecimal refundedAmount, Map<String,Long> pending, BigDecimal pendingRefundAmount,
        List<RecentRequest> recentRequests) {
    public record RequestCounts(long total, long waiting, long completed) {}
    public record RecentRequest(String id, String type, String orderId, String orderCode,
            String reason, String status, BigDecimal amount, String createdAt) {}
}
