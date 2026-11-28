package iuh.fit.soleva.core.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public class AssistantHistoryOutboxRepository {
    private final JdbcTemplate jdbc;
    public AssistantHistoryOutboxRepository(JdbcTemplate jdbc) { this.jdbc=jdbc; }
    public record Event(long id,long userId,String conversationId,long revision,String payload,LocalDateTime createdAt) { }

    public List<Event> pending(Long userId) {
        String filter=userId==null ? "" : " AND user_id=?";
        String sql="""
                SELECT id,user_id,conversation_id,revision,payload_json,created_at FROM assistant_history_outbox
                WHERE delivered_at IS NULL
                """+filter+" ORDER BY id LIMIT 100";
        return jdbc.query(sql,(r,n) -> new Event(r.getLong(1),r.getLong(2),r.getString(3),r.getLong(4),r.getString(5),r.getTimestamp(6).toLocalDateTime()),
                userId==null ? new Object[]{} : new Object[]{userId});
    }
    public void delivered(long id) {
        jdbc.update("UPDATE assistant_history_outbox SET delivered_at=UTC_TIMESTAMP(6),payload_json='{}' WHERE id=?",id);
    }
    public void failed(long id) {
        jdbc.update("UPDATE assistant_history_outbox SET attempts=attempts+1,next_attempt_at=TIMESTAMPADD(SECOND,15,UTC_TIMESTAMP(6)) WHERE id=?",id);
    }
    public boolean due() {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS(SELECT 1 FROM assistant_history_outbox WHERE delivered_at IS NULL AND next_attempt_at<=UTC_TIMESTAMP(6))
                """,Boolean.class));
    }
}
