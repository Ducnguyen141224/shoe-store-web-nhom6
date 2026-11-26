package iuh.fit.soleva.core.service;
import static iuh.fit.soleva.IntegratedFixtures.*;

import iuh.fit.soleva.core.dto.DashboardSummaryResponse;
import iuh.fit.soleva.core.entity.Order;
import iuh.fit.soleva.core.entity.ProductVariant;
import iuh.fit.soleva.core.repository.*;
import iuh.fit.soleva.presentation.exception.ApiException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private OrderItemRepository orderItemRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private ProductVariantRepository productVariantRepository;

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private RefundRepository refundRepository;

    @InjectMocks
    private DashboardService dashboardService;

    @Test
    @DisplayName("T06: Tính doanh thu thuần chính xác = Doanh thu đơn COMPLETED trừ tổng hoàn tiền COMPLETED")
    void shouldCalculateNetRevenueCorrectly() {
        // Given
        when(orderRepository.sumCompletedOrdersRevenue()).thenReturn(new BigDecimal("10000000"));
        when(refundRepository.sumTotalRefunded()).thenReturn(new BigDecimal("1500000"));
        when(orderRepository.count()).thenReturn(25L);
        when(productRepository.count()).thenReturn(10L);
        when(productVariantRepository.sumTotalStock()).thenReturn(120);
        when(productVariantRepository.findLowStockVariants(15)).thenReturn(Collections.emptyList());
        when(orderRepository.countActiveOrders()).thenReturn(20L);
        when(orderRepository.sumActiveOrdersTotal()).thenReturn(new BigDecimal("8000000"));
        when(orderRepository.findOrdersBetween(any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(Collections.emptyList());
        when(orderRepository.countByStatus(any())).thenReturn(5L);
        when(orderItemRepository.findTopSellingProducts(any(Pageable.class))).thenReturn(Collections.emptyList());
        when(orderRepository.findRecentOrders(any(Pageable.class))).thenReturn(Collections.emptyList());

        // When
        DashboardSummaryResponse response = dashboardService.getDashboardSummary(7, "all");

        // Then
        assertThat(response).isNotNull();
        assertThat(response.getTotalRevenue()).isEqualByComparingTo(new BigDecimal("8500000"));
        assertThat(response.getTotalOrders()).isEqualTo(25L);
        assertThat(response.getTotalProducts()).isEqualTo(10L);
        assertThat(response.getTotalStock()).isEqualTo(120L);
        assertThat(response.getAverageOrderValue()).isEqualByComparingTo(new BigDecimal("400000")); // 8000000 / 20
        assertThat(response.getRevenueChart()).hasSize(7);
    }

    @Test
    @DisplayName("T06: Doanh thu thuần không âm khi số tiền hoàn vượt quá doanh thu")
    void shouldNotReturnNegativeNetRevenue() {
        // Given
        when(orderRepository.sumCompletedOrdersRevenue()).thenReturn(new BigDecimal("2000000"));
        when(refundRepository.sumTotalRefunded()).thenReturn(new BigDecimal("5000000"));
        when(orderRepository.count()).thenReturn(5L);
        when(productRepository.count()).thenReturn(3L);
        when(productVariantRepository.sumTotalStock()).thenReturn(50);
        when(productVariantRepository.findLowStockVariants(15)).thenReturn(Collections.emptyList());
        when(orderRepository.countActiveOrders()).thenReturn(0L);
        when(orderRepository.sumActiveOrdersTotal()).thenReturn(BigDecimal.ZERO);
        when(orderRepository.findOrdersBetween(any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(Collections.emptyList());
        when(orderRepository.countByStatus(any())).thenReturn(1L);
        when(orderItemRepository.findTopSellingProducts(any(Pageable.class))).thenReturn(Collections.emptyList());
        when(orderRepository.findRecentOrders(any(Pageable.class))).thenReturn(Collections.emptyList());

        // When
        DashboardSummaryResponse response = dashboardService.getDashboardSummary(7, "all");

        // Then
        assertThat(response.getTotalRevenue()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(response.getAverageOrderValue()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    @DisplayName("T06: Biểu đồ doanh thu hàng ngày theo múi giờ Asia/Ho_Chi_Minh và loại trừ đơn CANCELLED")
    void shouldBuildDailyRevenueChartExcludingCancelledOrders() {
        // Given
        ZoneId vnZone = ZoneId.of("Asia/Ho_Chi_Minh");
        // ordered_at is stored in UTC; the service converts it to the Vietnamese calendar day.
        LocalDateTime now = LocalDateTime.now(java.time.ZoneOffset.UTC);

        Order completedOrder = orderFixture(v -> { v.setId(1L); v.setOrderCode("ORD-001"); v.setOrderedAt(now); v.setTotalAmount(new BigDecimal("1200000")); v.setStatus(iuh.fit.soleva.core.entity.OrderStatus.COMPLETED); });

        Order cancelledOrder = orderFixture(v -> { v.setId(2L); v.setOrderCode("ORD-002"); v.setOrderedAt(now); v.setTotalAmount(new BigDecimal("500000")); v.setStatus(iuh.fit.soleva.core.entity.OrderStatus.CANCELLED); });

        when(orderRepository.sumCompletedOrdersRevenue()).thenReturn(new BigDecimal("1200000"));
        when(refundRepository.sumTotalRefunded()).thenReturn(BigDecimal.ZERO);
        when(orderRepository.count()).thenReturn(2L);
        when(productRepository.count()).thenReturn(5L);
        when(productVariantRepository.sumTotalStock()).thenReturn(80);
        when(productVariantRepository.findLowStockVariants(15)).thenReturn(Collections.emptyList());
        when(orderRepository.countActiveOrders()).thenReturn(1L);
        when(orderRepository.sumActiveOrdersTotal()).thenReturn(new BigDecimal("1200000"));
        when(orderRepository.findOrdersBetween(any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(List.of(completedOrder, cancelledOrder));
        when(orderRepository.countByStatus(any())).thenReturn(1L);
        when(orderItemRepository.findTopSellingProducts(any(Pageable.class))).thenReturn(Collections.emptyList());
        when(orderRepository.findRecentOrders(any(Pageable.class))).thenReturn(Collections.emptyList());

        // When
        DashboardSummaryResponse response = dashboardService.getDashboardSummary(7, "all");

        // Then
        assertThat(response.getRevenueChart()).hasSize(7);
        // Điểm cuối cùng (hôm nay) phải có 1 đơn, doanh thu 1.200.000 (đã loại trừ cancelledOrder)
        var todayPoint = response.getRevenueChart().get(6);
        assertThat(todayPoint.getOrderCount()).isEqualTo(1);
        assertThat(todayPoint.getRevenue()).isEqualByComparingTo(new BigDecimal("1200000"));
    }

    @Test
    @DisplayName("T06: Thống kê trạng thái đơn hàng, Top sản phẩm bán chạy và danh sách 5 đơn mới nhất")
    void shouldReturnTopProductsAndRecentOrders() {
        // Given
        when(orderRepository.sumCompletedOrdersRevenue()).thenReturn(new BigDecimal("5000000"));
        when(refundRepository.sumTotalRefunded()).thenReturn(BigDecimal.ZERO);
        when(orderRepository.count()).thenReturn(15L);
        when(productRepository.count()).thenReturn(8L);
        when(productVariantRepository.sumTotalStock()).thenReturn(200);
        when(productVariantRepository.findLowStockVariants(15)).thenReturn(List.of(
                variantFixture(v -> { v.setId(1L); v.setStockQuantity(5); }),
                variantFixture(v -> { v.setId(2L); v.setStockQuantity(10); })
        ));
        when(orderRepository.countActiveOrders()).thenReturn(10L);
        when(orderRepository.sumActiveOrdersTotal()).thenReturn(new BigDecimal("5000000"));
        when(orderRepository.findOrdersBetween(any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(Collections.emptyList());

        when(orderRepository.countByStatus("PENDING_CONFIRMATION")).thenReturn(2L);
        when(orderRepository.countByStatus("CONFIRMED")).thenReturn(3L);
        when(orderRepository.countByStatus("SHIPPING")).thenReturn(4L);
        when(orderRepository.countByStatus("COMPLETED")).thenReturn(5L);
        when(orderRepository.countByStatus("CANCELLED")).thenReturn(1L);

        List<Object[]> mockTopProducts = new ArrayList<>();
        mockTopProducts.add(new Object[]{"PROD-001", "Giày Soleva Speed Runner", 50L, new BigDecimal("45000000")});
        when(orderItemRepository.findTopSellingProducts(any(Pageable.class))).thenReturn(mockTopProducts);

        Order recentOrder = orderFixture(v -> { v.setId(101L); v.setOrderCode("SOL-20261021-001"); v.setRecipientName("Nguyen Van A"); v.setOrderedAt(LocalDateTime.of(2026, 10, 21, 14, 30)); v.setTotalAmount(new BigDecimal("890000")); v.setStatus(iuh.fit.soleva.core.entity.OrderStatus.CONFIRMED); v.setPaymentMethod(iuh.fit.soleva.core.entity.PaymentMethod.COD); });
        when(orderRepository.findRecentOrders(any(Pageable.class))).thenReturn(List.of(recentOrder));

        // When
        DashboardSummaryResponse response = dashboardService.getDashboardSummary(7, "all");

        // Then
        assertThat(response.getLowStockCount()).isEqualTo(2L);
        assertThat(response.getOrderStatusCounts()).containsEntry("Chờ xác nhận", 2L);
        assertThat(response.getOrderStatusCounts()).containsEntry("Đã xác nhận", 3L);
        assertThat(response.getOrderStatusCounts()).containsEntry("Đang giao hàng", 4L);
        assertThat(response.getOrderStatusCounts()).containsEntry("Hoàn thành", 5L);
        assertThat(response.getOrderStatusCounts()).containsEntry("Đã hủy", 1L);
        assertThat(response.getOrderStatusCounts()).containsEntry("Đang xử lý", 7L); // 3 + 4

        assertThat(response.getTopSellingProducts()).hasSize(1);
        assertThat(response.getTopSellingProducts().get(0).getProductCode()).isEqualTo("PROD-001");
        assertThat(response.getTopSellingProducts().get(0).getQuantitySold()).isEqualTo(50L);

        assertThat(response.getRecentOrders()).hasSize(1);
        assertThat(response.getRecentOrders().get(0).getOrderCode()).isEqualTo("SOL-20261021-001");
        assertThat(response.getRecentOrders().get(0).getStatus()).isEqualTo("Đã xác nhận");
        assertThat(response.getRecentOrders().get(0).getOrderedAt()).isEqualTo("21/10/2026 21:30");
    }

    @Test
    @DisplayName("Từ chối tham số days ngoài khoảng 1..365")
    void shouldRejectOutOfBoundsDaysParameter() {
        assertThatThrownBy(() -> dashboardService.getDashboardSummary(0, "all"))
                .isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> dashboardService.getDashboardSummary(366, "all"))
                .isInstanceOf(ApiException.class);
    }
}
