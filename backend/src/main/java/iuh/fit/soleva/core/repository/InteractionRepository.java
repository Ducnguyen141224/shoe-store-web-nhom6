package iuh.fit.soleva.core.repository;

import iuh.fit.soleva.core.dto.InteractionRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Repository
public class InteractionRepository {
    private final JdbcTemplate jdbc;
    public InteractionRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public void insert(long userId, InteractionRequest event) {
        jdbc.update("""
                INSERT IGNORE INTO user_interaction_events (id,user_id,event_type,product_id,occurred_at)
                VALUES (?,?,?,?,UTC_TIMESTAMP(6))
                """, event.id().toString(), userId, event.type().name(), event.productId());
    }

    public List<Map<String, Object>> counts(LocalDateTime since) {
        return jdbc.queryForList("""
                SELECT event_type AS eventType, COUNT(*) AS total
                FROM user_interaction_events WHERE occurred_at >= ? GROUP BY event_type
                """, since);
    }

    public List<Map<String, Object>> topProducts(LocalDateTime since) {
        return jdbc.queryForList("""
                SELECT e.product_id AS productId, p.name AS productName, e.event_type AS eventType, COUNT(*) AS total
                FROM user_interaction_events e JOIN products p ON p.id=e.product_id
                WHERE e.occurred_at >= ? GROUP BY e.product_id,p.name,e.event_type
                ORDER BY total DESC LIMIT 15
                """, since);
    }

    public List<Map<String, Object>> interests(long userId, LocalDateTime since) {
        return jdbc.queryForList("""
                SELECT p.id AS productId, p.name AS productName, p.category_id AS categoryId,
                       c.name AS categoryName, p.price, p.gender,
                       SUM(CASE e.event_type WHEN 'CART_ADD' THEN 4
                           WHEN 'AI_RECOMMENDATION_CLICK' THEN 2 ELSE 1 END) AS interestScore
                FROM user_interaction_events e JOIN products p ON p.id=e.product_id
                JOIN categories c ON c.id=p.category_id
                WHERE e.user_id=? AND e.occurred_at>=? AND p.lifecycle_status='ACTIVE' AND c.active=true
                GROUP BY p.id,p.name,p.category_id,c.name,p.price,p.gender
                ORDER BY interestScore DESC, p.id LIMIT 100
                """, userId, since);
    }
}
