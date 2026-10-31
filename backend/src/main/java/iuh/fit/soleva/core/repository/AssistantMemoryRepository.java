package iuh.fit.soleva.core.repository;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import iuh.fit.soleva.core.model.AssistantConversation;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import static iuh.fit.soleva.core.service.CheckoutPricingService.conflict;

@Repository
public class AssistantMemoryRepository {
    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    public AssistantMemoryRepository(JdbcTemplate jdbc, ObjectMapper json) { this.jdbc=jdbc; this.json=json; }
    public record Snapshot(long revision, AssistantConversation state) { }

    public Snapshot load(long userId, boolean lock) {
        jdbc.update("INSERT IGNORE INTO assistant_conversations(user_id,state_json) VALUES (?,?)",
                userId, encode(AssistantConversation.empty()));
        return jdbc.queryForObject("SELECT revision,state_json FROM assistant_conversations WHERE user_id=?"
                        + (lock ? " FOR UPDATE" : ""),
                (row,n) -> new Snapshot(row.getLong("revision"), decode(row.getString("state_json"))), userId);
    }

    public long save(long userId, long revision, AssistantConversation state) {
        int changed=jdbc.update("""
                UPDATE assistant_conversations SET state_json=?,revision=revision+1,updated_at=UTC_TIMESTAMP(6)
                WHERE user_id=? AND revision=?
                """, encode(state),userId,revision);
        if (changed!=1) throw conflict("ASSISTANT_CHANGED", "Hội thoại đã thay đổi ở yêu cầu khác. Hãy tải lại hội thoại.");
        return revision+1;
    }
    private String encode(AssistantConversation state) {
        try { return json.writeValueAsString(state); }
        catch (JsonProcessingException error) { throw new IllegalStateException("Không lưu được hội thoại.",error); }
    }
    private AssistantConversation decode(String state) {
        try { return json.readValue(state,AssistantConversation.class); }
        catch (JsonProcessingException error) { throw new IllegalStateException("Không đọc được hội thoại.",error); }
    }
}
