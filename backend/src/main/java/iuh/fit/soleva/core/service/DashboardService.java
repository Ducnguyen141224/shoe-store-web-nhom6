package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.DashboardSummaryResponse;
import iuh.fit.soleva.core.dto.DashboardSummaryResponse.DailyRevenuePoint;
import iuh.fit.soleva.core.dto.DashboardSummaryResponse.RecentOrderItem;
import iuh.fit.soleva.core.dto.DashboardSummaryResponse.TopProductItem;
import iuh.fit.soleva.core.entity.Order;
import iuh.fit.soleva.core.repository.*;
import iuh.fit.soleva.presentation.exception.ApiException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class DashboardService {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final ProductRepository productRepository;
    private final ProductVariantRepository productVariantRepository;
    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;

    private static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATETIME_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    @Transactional(readOnly = true)
    public DashboardSummaryResponse getDashboardSummary(int days, String metric) {
        if (days < 1 || days > 365) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_INPUT",
                    "Tham số 'days' phải nằm trong khoảng 1 đến 365.");
        }
        log.info("Lấy số liệu Dashboard cho {} ngày gần nhất, tiêu chí metric [{}]", days, metric);

        // 1. Tính doanh thu thực tế (đơn COMPLETED - hoàn tiền COMPLETED)
        BigDecimal completedOrdersRev = orderRepository.sumCompletedOrdersRevenue();
        BigDecimal totalRefunded = refundRepository.sumTotalRefunded();
        BigDecimal netRevenue = completedOrdersRev.subtract(totalRefunded);
        if (netRevenue.compareTo(BigDecimal.ZERO) < 0) {
            netRevenue = BigDecimal.ZERO;
        }

        // 2. Thống kê tổng số lượng
        long totalOrders = orderRepository.count();
        long totalProducts = productRepository.count();
        long totalStock = productVariantRepository.sumTotalStock();
        long lowStockCount = productVariantRepository.findLowStockVariants(15).size();

        // 3. Giá trị đơn trung bình (AOV)
        long activeOrdersCount = orderRepository.countActiveOrders();
        BigDecimal activeOrdersTotal = orderRepository.sumActiveOrdersTotal();
        BigDecimal aov = activeOrdersCount > 0
                ? activeOrdersTotal.divide(BigDecimal.valueOf(activeOrdersCount), 0, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        // 4. Biểu đồ doanh thu theo ngày
        LocalDate today = LocalDate.now(VIETNAM_ZONE);
        LocalDate startDate = today.minusDays(days - 1L);
        LocalDateTime startDateTime = startDate.atStartOfDay(VIETNAM_ZONE).withZoneSameInstant(java.time.ZoneOffset.UTC).toLocalDateTime();
        LocalDateTime endDateTime = today.plusDays(1).atStartOfDay(VIETNAM_ZONE).withZoneSameInstant(java.time.ZoneOffset.UTC).toLocalDateTime();

        List<Order> ordersInRange = orderRepository.findOrdersBetween(startDateTime, endDateTime);

        // Khởi tạo các mốc ngày liên tục
        Map<LocalDate, BigDecimal> dailyRevenueMap = new LinkedHashMap<>();
        Map<LocalDate, Integer> dailyOrderCountMap = new LinkedHashMap<>();
        for (int i = 0; i < days; i++) {
            LocalDate d = startDate.plusDays(i);
            dailyRevenueMap.put(d, BigDecimal.ZERO);
            dailyOrderCountMap.put(d, 0);
        }

        boolean completedOnly = "completed".equalsIgnoreCase(metric);
        for (Order order : ordersInRange) {
            if ("CANCELLED".equalsIgnoreCase(order.getStatus().name())) {
                continue; // Loại trừ đơn hủy
            }
            if (completedOnly && !"COMPLETED".equalsIgnoreCase(order.getStatus().name())) {
                continue; // Chỉ tính đơn hoàn thành nếu chọn completed
            }

            LocalDate orderDate = order.getOrderedAt().atZone(java.time.ZoneOffset.UTC)
                    .withZoneSameInstant(VIETNAM_ZONE).toLocalDate();

            if (dailyRevenueMap.containsKey(orderDate)) {
                dailyRevenueMap.merge(orderDate, order.getTotalAmount(), BigDecimal::add);
                dailyOrderCountMap.merge(orderDate, 1, Integer::sum);
            }
        }

        List<DailyRevenuePoint> revenueChart = new ArrayList<>();
        for (Map.Entry<LocalDate, BigDecimal> entry : dailyRevenueMap.entrySet()) {
            revenueChart.add(DailyRevenuePoint.builder()
                    .date(entry.getKey().format(DATE_FMT))
                    .revenue(entry.getValue())
                    .orderCount(dailyOrderCountMap.getOrDefault(entry.getKey(), 0))
                    .build());
        }

        // 5. Thống kê theo trạng thái đơn hàng
        Map<String, Long> statusCounts = new HashMap<>();
        statusCounts.put("Chờ xác nhận", orderRepository.countByStatus("PENDING_CONFIRMATION"));
        statusCounts.put("Đã xác nhận", orderRepository.countByStatus("CONFIRMED"));
        statusCounts.put("Đang giao hàng", orderRepository.countByStatus("SHIPPING"));
        statusCounts.put("Hoàn thành", orderRepository.countByStatus("COMPLETED"));
        statusCounts.put("Đã hủy", orderRepository.countByStatus("CANCELLED"));
        statusCounts.put("Đang xử lý", statusCounts.get("Đã xác nhận") + statusCounts.get("Đang giao hàng"));

        // 6. Top 5 sản phẩm bán chạy nhất
        List<Object[]> topProductsRaw = orderItemRepository.findTopSellingProducts(PageRequest.of(0, 5));
        List<TopProductItem> topProducts = new ArrayList<>();
        for (Object[] row : topProductsRaw) {
            String code = (String) row[0];
            String name = (String) row[1];
            long qty = ((Number) row[2]).longValue();
            BigDecimal rev = (BigDecimal) row[3];
            topProducts.add(TopProductItem.builder()
                    .productCode(code)
                    .productName(name)
                    .quantitySold(qty)
                    .totalRevenue(rev)
                    .build());
        }

        // 7. Đơn hàng mới nhất (5 đơn)
        List<Order> recentOrdersList = orderRepository.findRecentOrders(PageRequest.of(0, 5));
        List<RecentOrderItem> recentOrders = new ArrayList<>();
        for (Order o : recentOrdersList) {
            String statusDisplay;
            switch (o.getStatus().name()) {
                case "CONFIRMED" -> statusDisplay = "Đã xác nhận";
                case "SHIPPING" -> statusDisplay = "Đang giao hàng";
                case "COMPLETED" -> statusDisplay = "Hoàn thành";
                case "CANCELLED" -> statusDisplay = "Đã hủy";
                default -> statusDisplay = "Chờ xác nhận";
            }

            recentOrders.add(RecentOrderItem.builder()
                    .orderId(o.getId())
                    .orderCode(o.getOrderCode())
                    .recipientName(o.getRecipientName())
                    .orderedAt(o.getOrderedAt().atZone(java.time.ZoneOffset.UTC).withZoneSameInstant(VIETNAM_ZONE).format(DATETIME_FMT))
                    .totalAmount(o.getTotalAmount())
                    .status(statusDisplay)
                    .paymentMethod(o.getPaymentMethod().name())
                    .build());
        }

        return DashboardSummaryResponse.builder()
                .totalRevenue(netRevenue)
                .totalOrders(totalOrders)
                .totalProducts(totalProducts)
                .averageOrderValue(aov)
                .totalStock(totalStock)
                .lowStockCount(lowStockCount)
                .revenueChart(revenueChart)
                .orderStatusCounts(statusCounts)
                .topSellingProducts(topProducts)
                .recentOrders(recentOrders)
                .build();
    }
}
