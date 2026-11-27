package iuh.fit.soleva.core.repository;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import iuh.fit.soleva.core.model.AssistantConversation;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import java.util.UUID;
import static iuh.fit.soleva.core.service.CheckoutPricingService.conflict;

@Repository
public class AssistantMemoryRepository {
    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    public AssistantMemoryRepository(JdbcTemplate jdbc, ObjectMapper json) { this.jdbc=jdbc; this.json=json; }
    public record Snapshot(long revision, AssistantConversation state, String conversationId) {
        public Snapshot(long revision, AssistantConversation state) { this(revision,state,null); }
    }

    @Transactional
    public Snapshot load(long userId, boolean lock) {
        // An upsert takes an exclusive account lock before reading, including simultaneous first visits.
        jdbc.update("""
                INSERT INTO assistant_chat_accounts(user_id,conversation_id) VALUES (?,?)
                ON DUPLICATE KEY UPDATE user_id=VALUES(user_id)
                """,userId,UUID.randomUUID().toString());
        int created=jdbc.update("""
                INSERT IGNORE INTO assistant_conversations(user_id,conversation_id,state_json)
                SELECT user_id,conversation_id,? FROM assistant_chat_accounts WHERE user_id=?
                """,encode(AssistantConversation.empty()),userId);
        if (created==1) jdbc.update("""
                INSERT INTO assistant_history_outbox(user_id,conversation_id,revision,payload_json)
                SELECT c.user_id,c.conversation_id,a.revision,c.state_json FROM assistant_conversations c
                JOIN assistant_chat_accounts a ON a.user_id=c.user_id AND a.conversation_id=c.conversation_id WHERE a.user_id=?
                """,userId);
        return jdbc.queryForObject("""
                SELECT a.revision,c.state_json,a.conversation_id FROM assistant_chat_accounts a
                JOIN assistant_conversations c ON c.user_id=a.user_id AND c.conversation_id=a.conversation_id
                WHERE a.user_id=?
                """+(lock ? " FOR UPDATE" : ""),
                (row,n) -> new Snapshot(row.getLong(1),decode(row.getString(2)),row.getString(3)),userId);
    }

    @Transactional
    public long save(long userId, long revision, AssistantConversation state) {
        int changed=jdbc.update("UPDATE assistant_chat_accounts SET revision=revision+1 WHERE user_id=? AND revision=?",userId,revision);
        if (changed!=1) throw conflict("ASSISTANT_CHANGED", "Hội thoại đã thay đổi ở yêu cầu khác. Hãy tải lại hội thoại.");
        String payload=encode(state);
        jdbc.update("""
                UPDATE assistant_conversations c JOIN assistant_chat_accounts a
                ON a.user_id=c.user_id AND a.conversation_id=c.conversation_id
                SET c.state_json=?,c.revision=a.revision,c.updated_at=UTC_TIMESTAMP(6) WHERE c.user_id=?
                """,payload,userId);
        jdbc.update("""
                INSERT INTO assistant_history_outbox(user_id,conversation_id,revision,payload_json)
                SELECT user_id,conversation_id,revision,? FROM assistant_chat_accounts WHERE user_id=?
                """,payload,userId);
        return revision+1;
    }

    @Transactional
    public Snapshot start(long userId) {
        var old=load(userId,true);
        String id=UUID.randomUUID().toString();
        jdbc.update("INSERT INTO assistant_conversations(user_id,conversation_id,state_json) VALUES (?,?,?)",
                userId,id,encode(AssistantConversation.empty()));
        jdbc.update("UPDATE assistant_chat_accounts SET conversation_id=? WHERE user_id=?",id,userId);
        save(userId,old.revision(),AssistantConversation.empty());
        return load(userId,false);
    }

    @Transactional
    public Snapshot activate(long userId, String id) {
        var old=load(userId,true);
        var states=jdbc.query("SELECT state_json FROM assistant_conversations WHERE user_id=? AND conversation_id=? AND deleted=FALSE",
                (r,n) -> decode(r.getString(1)),userId,id);
        if (states.isEmpty()) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND,"Không tìm thấy cuộc trò chuyện.");
        if (id.equals(old.conversationId())) return old;
        jdbc.update("UPDATE assistant_chat_accounts SET conversation_id=? WHERE user_id=?",id,userId);
        save(userId,old.revision(),states.getFirst());
        return load(userId,false);
    }

    public boolean owns(long userId,String id) {
        return Integer.valueOf(1).equals(jdbc.queryForObject(
                "SELECT COUNT(*) FROM assistant_conversations WHERE user_id=? AND conversation_id=? AND deleted=FALSE",Integer.class,userId,id));
    }

    @Transactional
    public void delete(long userId,String id) {
        var active=load(userId,true);
        if (!owns(userId,id)) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND,"Không tìm thấy cuộc trò chuyện.");
        if (id.equals(active.conversationId())) start(userId);
        jdbc.update("UPDATE assistant_conversations SET deleted=TRUE,state_json=? WHERE user_id=? AND conversation_id=?",encode(AssistantConversation.empty()),userId,id);
        jdbc.update("""
                INSERT INTO assistant_history_outbox(user_id,conversation_id,revision,payload_json)
                SELECT user_id,?,revision,'{\"deleted\":true}' FROM assistant_chat_accounts WHERE user_id=?
                """,id,userId);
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
