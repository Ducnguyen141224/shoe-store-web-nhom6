package iuh.fit.soleva.core.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;

@Repository
public class CustomerOrderMetricsRepository {
    private final JdbcTemplate jdbc;

    public CustomerOrderMetricsRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public long orderCount(long userId) {
        Long count = jdbc.queryForObject("select count(*) from orders where user_id = ?",
                Long.class, userId);
        return count == null ? 0 : count;
    }

    public BigDecimal paidCompletedTotal(long userId) {
        BigDecimal total = jdbc.queryForObject("select coalesce(sum(greatest(o.total_amount - " +
                        "coalesce((select sum(r.amount) from refunds r where r.payment_id=p.id and r.status='COMPLETED'),0),0)), 0) " +
                        "from orders o join payments p on p.order_id = o.id " +
                        "where o.user_id = ? and o.status = 'COMPLETED' and p.status in ('PAID','REFUND_PENDING','PARTIALLY_REFUNDED','REFUNDED')",
                BigDecimal.class, userId);
        return total == null ? BigDecimal.ZERO : total;
    }
}
