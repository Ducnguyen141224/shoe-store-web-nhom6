package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.entity.*;
import iuh.fit.soleva.core.repository.*;
import iuh.fit.soleva.presentation.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import static iuh.fit.soleva.IntegratedFixtures.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {
    @Mock OrderRepository orders;
    @Mock OrderItemRepository items;
    @Mock ProductRepository products;
    @Mock ProductVariantRepository variants;
    @Mock PaymentRepository payments;
    @Mock RefundRepository refunds;
    @InjectMocks DashboardService service;

    private void setup(List<Order> data) { setup(data,"0","0"); }
    private void setup(List<Order> data, String cash, String transfer) {
        when(orders.findOrdersBetween(any(), any())).thenReturn(data);
        when(refunds.sumRefundedForOrdersBetween(any(), any())).thenReturn(BigDecimal.ZERO);
        when(payments.sumCollectedBetween(eq("COD"), any(), any())).thenReturn(new BigDecimal(cash));
        when(payments.sumCollectedBetween(eq("BANK_QR"), any(), any())).thenReturn(new BigDecimal(transfer));
    }
    private Order order(long id, String status, String amount, LocalDateTime time) {
        return orderFixture(o -> { o.setId(id); o.setOrderedAt(time); o.setStatus(OrderStatus.valueOf(status));
            o.setTotalAmount(new BigDecimal(amount)); o.setOrderCode("SLV"+id); o.setRecipientName("Customer"); o.setPaymentMethod(PaymentMethod.COD); });
    }
    @Test void rejectsInvalidRangeBeforeDatabaseCalls() {
        LocalDate day=LocalDate.of(2026,11,30);
        assertThatThrownBy(()->service.getDashboardSummary(0,"all")).isInstanceOf(ApiException.class);
        assertThatThrownBy(()->service.getDashboardSummary(366,"all")).isInstanceOf(ApiException.class);
        assertThatThrownBy(()->service.getDashboardSummary(7,"wrong")).isInstanceOf(ApiException.class);
        assertThatThrownBy(()->service.getDashboardSummary(7,"all",day,null)).isInstanceOf(ApiException.class);
        assertThatThrownBy(()->service.getDashboardSummary(7,"all",day,day.minusDays(1))).isInstanceOf(ApiException.class);
        assertThatThrownBy(()->service.getDashboardSummary(7,"all",day.minusDays(365),day)).isInstanceOf(ApiException.class);
        verifyNoInteractions(orders,payments,refunds);
    }
    @Test void customRangeUsesVietnamMidnightAndIncludesEndDate() {
        setup(List.of());
        LocalDate from=LocalDate.of(2026,11,28),to=LocalDate.of(2026,11,30);
        var result=service.getDashboardSummary(30,"all",from,to);
        LocalDateTime start=LocalDateTime.of(2026,11,27,17,0),end=LocalDateTime.of(2026,11,30,17,0);
        verify(orders).findOrdersBetween(start,end);
        verify(payments).sumCollectedBetween("COD","2026-11-27 17:00","2026-11-30 17:00");
        verify(payments).sumCollectedBetween("BANK_QR","2026-11-27 17:00","2026-11-30 17:00");
        assertThat(result.getDays()).isEqualTo(3);
        assertThat(result.getStartDate()).isEqualTo("2026-11-28");
        assertThat(result.getEndDate()).isEqualTo("2026-11-30");
        assertThat(result.getRevenueChart()).hasSize(3);
    }
    @Test void separatesCashAndTransfersFromCompletedRevenue() {
        var time=LocalDateTime.of(2026,11,30,8,0);
        setup(List.of(order(1,"COMPLETED","1000000",time),order(2,"CONFIRMED","600000",time),order(3,"CANCELLED","900000",time)),"300000","1300000");
        when(refunds.sumRefundedForOrdersBetween(any(),any())).thenReturn(new BigDecimal("200000"));
        var r=service.getDashboardSummary(30,"completed",LocalDate.of(2026,11,30),LocalDate.of(2026,11,30));
        assertThat(r.getTotalRevenue()).isEqualByComparingTo("800000");
        assertThat(r.getCashCollected()).isEqualByComparingTo("300000");
        assertThat(r.getTransferCollected()).isEqualByComparingTo("1300000");
        assertThat(r.getTotalOrders()).isEqualTo(3);
        assertThat(r.getOrderStatusCounts()).containsEntry("Đã hủy",1L);
        assertThat(r.getRevenueChart().getFirst().getRevenue()).isEqualByComparingTo("1000000");
        assertThat(r.getRevenueChart().getFirst().getOrderCount()).isEqualTo(1);
    }
    @Test void excludesNextMidnightAndCancelledOrdersFromChart() {
        setup(List.of(order(1,"CONFIRMED","600000",LocalDateTime.of(2026,11,30,16,59)),
            order(2,"CANCELLED","100000",LocalDateTime.of(2026,11,30,10,0)),
            order(3,"COMPLETED","900000",LocalDateTime.of(2026,11,30,17,0))));
        var r=service.getDashboardSummary(7,"all",LocalDate.of(2026,11,30),LocalDate.of(2026,11,30));
        assertThat(r.getTotalOrders()).isEqualTo(2);
        assertThat(r.getRevenueChart().getFirst().getRevenue()).isEqualByComparingTo("600000");
        assertThat(r.getRevenueChart().getFirst().getOrderCount()).isEqualTo(1);
    }
    @Test void presetsUseTodayInVietnamAndEmptyDataProducesZeroes() {
        setup(List.of());
        var r=service.getDashboardSummary(7,"all");
        LocalDate today=LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        assertThat(r.getStartDate()).isEqualTo(today.minusDays(6).toString());
        assertThat(r.getEndDate()).isEqualTo(today.toString());
        assertThat(r.getRevenueChart()).hasSize(7);
        assertThat(r.getCashCollected()).isEqualByComparingTo("0");
        assertThat(r.getTransferCollected()).isEqualByComparingTo("0");
        assertThat(r.getTotalOrders()).isZero();
    }
    @Test void topProductsAndRecentOrdersUseTheSelectedRange() {
        setup(List.of(order(1,"COMPLETED","900000",LocalDateTime.of(2026,11,30,8,30))));
        when(items.findTopSellingProductsBetween(any(),any(),any())).thenReturn(java.util.Collections.singletonList(new Object[]{"P1","Sneaker",5L,new BigDecimal("4500000")}));
        var r=service.getDashboardSummary(30,"all",LocalDate.of(2026,11,30),LocalDate.of(2026,11,30));
        assertThat(r.getTopSellingProducts()).hasSize(1);
        assertThat(r.getTopSellingProducts().getFirst().getQuantitySold()).isEqualTo(5);
        assertThat(r.getRecentOrders().getFirst().getOrderedAt()).isEqualTo("30/11/2026 15:30");
        verify(items).findTopSellingProductsBetween(eq(LocalDateTime.of(2026,11,29,17,0)),eq(LocalDateTime.of(2026,11,30,17,0)),any());
    }
}
