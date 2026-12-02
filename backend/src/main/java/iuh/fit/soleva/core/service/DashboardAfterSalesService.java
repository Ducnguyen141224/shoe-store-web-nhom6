package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.DashboardAfterSalesResponse;
import iuh.fit.soleva.core.dto.DashboardAfterSalesResponse.*;
import iuh.fit.soleva.core.repository.DashboardAfterSalesRepository;
import iuh.fit.soleva.presentation.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Service
@RequiredArgsConstructor
public class DashboardAfterSalesService {
    private final DashboardAfterSalesRepository repository;

    @Transactional(readOnly=true)
    public DashboardAfterSalesResponse summary(LocalDate from, LocalDate to) {
        if (from==null || to==null || to.isBefore(from) || java.time.temporal.ChronoUnit.DAYS.between(from,to)>=365) {
            throw new ApiException(HttpStatus.BAD_REQUEST,"INVALID_INPUT","Chọn đủ khoảng ngày hợp lệ, tối đa 365 ngày.");
        }
        String start=from.atStartOfDay().minusHours(7).toString().replace('T',' ');
        String end=to.plusDays(1).atStartOfDay().minusHours(7).toString().replace('T',' ');
        var totals=repository.totals(start,end);
        var requests=repository.requests(start,end);
        var pending=repository.pending();
        Map<String,Long> waiting=new LinkedHashMap<>();
        for(String key:List.of("cancellations","exchanges","returns","refunds")) waiting.put(key,number(pending,key));
        var recent=repository.recent(start,end).stream().map(row -> new RecentRequest(
                row.get("requestId").toString(),(String)row.get("kind"),row.get("orderId").toString(),
                (String)row.get("orderCode"),(String)row.get("reason"),(String)row.get("status"),
                row.get("amount")==null ? null : amount(row,"amount"),
                ((LocalDateTime)row.get("createdAt")).atOffset(ZoneOffset.UTC)
                    .atZoneSameInstant(ZoneId.of("Asia/Ho_Chi_Minh")).toOffsetDateTime().toString())).toList();
        return new DashboardAfterSalesResponse(number(totals,"cancelled"),counts(requests,"EXCHANGE"),
                counts(requests,"RETURN"),amount(totals,"refunded"),waiting,amount(pending,"refundAmount"),recent);
    }
    private RequestCounts counts(List<Map<String,Object>> rows,String kind) {
        long total=0,waiting=0,completed=0;
        for(var row:rows) {
            if(!kind.equals(row.get("kind"))) continue;
            long n=number(row,"total"); total+=n;
            if(List.of("REQUESTED","APPROVED","SHIPPING","DELIVERY_FAILED").contains(row.get("status"))) waiting+=n;
            if("COMPLETED".equals(row.get("status"))) completed+=n;
        }
        return new RequestCounts(total,waiting,completed);
    }
    private long number(Map<String,Object> row,String key) { return ((Number)row.get(key)).longValue(); }
    private BigDecimal amount(Map<String,Object> row,String key) { return new BigDecimal(row.get(key).toString()); }
}
