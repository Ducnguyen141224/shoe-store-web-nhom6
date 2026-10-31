package iuh.fit.soleva.core.repository;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import iuh.fit.soleva.core.model.AssistantOrderDraft;
import iuh.fit.soleva.core.service.OrderNotFoundException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class AssistantDraftRepository {
    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    public AssistantDraftRepository(JdbcTemplate jdbc, ObjectMapper json) { this.jdbc=jdbc; this.json=json; }
    public record Stored(String id, AssistantOrderDraft draft, Long orderId) { }

    public void insert(String id, long userId, AssistantOrderDraft draft) {
        try {
            jdbc.update("INSERT INTO assistant_order_drafts(id,user_id,selection_id,payload_json) VALUES (?,?,?,?)",
                    id,userId,draft.selection().id(),json.writeValueAsString(draft));
        } catch (JsonProcessingException error) { throw new IllegalStateException("Không lưu được đơn nháp.",error); }
    }

    public Stored load(String id, long userId, boolean lock) {
        var rows=jdbc.query("SELECT id,payload_json,order_id FROM assistant_order_drafts WHERE id=? AND user_id=?"
                        +(lock ? " FOR UPDATE" : ""), (row,n) -> {
                    try {
                        Number order=(Number)row.getObject("order_id");
                        return new Stored(row.getString("id"),json.readValue(row.getString("payload_json"),AssistantOrderDraft.class),
                                order==null ? null : order.longValue());
                    } catch (JsonProcessingException error) { throw new IllegalStateException("Không đọc được đơn nháp.",error); }
                },id,userId);
        if (rows.isEmpty()) throw new OrderNotFoundException();
        return rows.getFirst();
    }

    public void complete(String id, long userId, long orderId) {
        jdbc.update("UPDATE assistant_order_drafts SET order_id=? WHERE id=? AND user_id=? AND order_id IS NULL",
                orderId,id,userId);
    }
}
