package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.repository.DashboardAfterSalesRepository;
import iuh.fit.soleva.presentation.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DashboardAfterSalesServiceTest {
    @Mock DashboardAfterSalesRepository repository;
    @InjectMocks DashboardAfterSalesService service;
    private final LocalDate day=LocalDate.of(2026,11,30);
    private void empty() {
        when(repository.totals(anyString(),anyString())).thenReturn(Map.of("cancelled",0,"refunded",BigDecimal.ZERO));
        when(repository.pending()).thenReturn(Map.of("cancellations",2,"exchanges",3,"returns",4,"refunds",1,"refundAmount",new BigDecimal("500000")));
    }
    @Test void rejectsMissingReversedAndOversizedRanges() {
        assertThatThrownBy(()->service.summary(null,day)).isInstanceOf(ApiException.class);
        assertThatThrownBy(()->service.summary(day,day.minusDays(1))).isInstanceOf(ApiException.class);
        assertThatThrownBy(()->service.summary(day.minusDays(365),day)).isInstanceOf(ApiException.class);
        verifyNoInteractions(repository);
    }
    @Test void usesUtcBoundariesAndKeepsCurrentQueueOutsideDateFilter() {
        empty();
        var result=service.summary(day,day);
        verify(repository).totals("2026-11-29 17:00","2026-11-30 17:00");
        verify(repository).recent("2026-11-29 17:00","2026-11-30 17:00");
        verify(repository).pending();
        assertThat(result.pending()).containsEntry("exchanges",3L).containsEntry("returns",4L);
        assertThat(result.pendingRefundAmount()).isEqualByComparingTo("500000");
        assertThat(result.exchanges().total()).isZero();
        assertThat(result.recentRequests()).isEmpty();
    }
    @Test void distinguishesRequestStatesAndConvertsHistoryToVietnamTime() {
        empty();
        when(repository.requests(anyString(),anyString())).thenReturn(List.of(
            Map.of("kind","EXCHANGE","status","REQUESTED","total",2),
            Map.of("kind","EXCHANGE","status","APPROVED","total",1),
            Map.of("kind","EXCHANGE","status","SHIPPING","total",2),
            Map.of("kind","EXCHANGE","status","DELIVERY_FAILED","total",1),
            Map.of("kind","EXCHANGE","status","COMPLETED","total",4),
            Map.of("kind","EXCHANGE","status","REJECTED","total",1),
            Map.of("kind","RETURN","status","COMPLETED","total",2)));
        var row=new HashMap<String,Object>();
        row.put("requestId",1L);row.put("orderId",9L);row.put("kind","EXCHANGE");row.put("orderCode","SLV9");
        row.put("reason","Size chưa vừa");row.put("status","REQUESTED");row.put("amount",null);
        row.put("createdAt",LocalDateTime.of(2026,11,29,17,30));
        when(repository.recent(anyString(),anyString())).thenReturn(List.of(row));
        var result=service.summary(day,day);
        assertThat(result.exchanges().total()).isEqualTo(11);
        assertThat(result.exchanges().waiting()).isEqualTo(6);
        assertThat(result.exchanges().completed()).isEqualTo(4);
        assertThat(result.returns().total()).isEqualTo(2);
        assertThat(result.recentRequests().getFirst().amount()).isNull();
        assertThat(result.recentRequests().getFirst().createdAt()).startsWith("2026-11-30T00:30");
    }
}
