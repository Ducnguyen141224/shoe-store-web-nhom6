package iuh.fit.soleva.core.dto;

import lombok.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DashboardSummaryResponse {
    private String startDate;
    private String endDate;
    private int days;
    private BigDecimal cashCollected;
    private BigDecimal transferCollected;


    /** Doanh thu thực tế = tổng tiền đơn hàng COMPLETED - tổng tiền hoàn COMPLETED */
    private BigDecimal totalRevenue;

    /** Tổng số đơn hàng trong hệ thống */
    private long totalOrders;

    /** Tổng số sản phẩm (mẫu giày) */
    private long totalProducts;

    /** Giá trị trung bình mỗi đơn hàng */
    private BigDecimal averageOrderValue;

    /** Tổng số lượng giày tồn kho */
    private long totalStock;

    /** Số mẫu giày có tồn kho dưới 15 đôi */
    private long lowStockCount;

    /** Chuỗi điểm biểu đồ doanh thu theo ngày */
    private List<DailyRevenuePoint> revenueChart;

    /** Thống kê số lượng đơn theo từng trạng thái */
    private Map<String, Long> orderStatusCounts;

    /** Danh sách top sản phẩm bán chạy nhất */
    private List<TopProductItem> topSellingProducts;

    /** 5 - 10 đơn hàng mới nhất */
    private List<RecentOrderItem> recentOrders;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class DailyRevenuePoint {
        private String date; // dd/MM/yyyy
        private BigDecimal revenue;
        private int orderCount;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class TopProductItem {
        private String productCode;
        private String productName;
        private long quantitySold;
        private BigDecimal totalRevenue;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class RecentOrderItem {
        private Long orderId;
        private String orderCode;
        private String recipientName;
        private String orderedAt; // dd/MM/yyyy HH:mm
        private BigDecimal totalAmount;
        private String status;
        private String paymentMethod;
    }
}
