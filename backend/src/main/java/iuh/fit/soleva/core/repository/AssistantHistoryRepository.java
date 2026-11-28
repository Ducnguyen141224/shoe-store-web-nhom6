package iuh.fit.soleva.core.repository;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mongodb.client.model.*;
import iuh.fit.soleva.core.model.AssistantConversation;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Repository;
import java.time.ZoneOffset;
import java.util.*;
import static com.mongodb.client.model.Filters.*;
import static com.mongodb.client.model.Sorts.*;

@Repository
public class AssistantHistoryRepository {
    private final MongoTemplate mongo;
    private final ObjectMapper json;
    private volatile boolean indexed;
    public AssistantHistoryRepository(MongoTemplate mongo,ObjectMapper json) { this.mongo=mongo; this.json=json; }
    public record Summary(String id,String title,Date createdAt,Date updatedAt,long messageCount) { }
    public record Page(List<AssistantConversation.Entry> messages,String before,boolean hasMore) { }

    private synchronized void indexes() {
        if (indexed) return;
        mongo.getCollection("chat_conversations").createIndex(Indexes.compoundIndex(Indexes.ascending("userId"),Indexes.descending("updatedAt","_id")));
        mongo.getCollection("chat_messages").createIndex(Indexes.compoundIndex(Indexes.ascending("userId","conversationId"),Indexes.descending("sequence")));
        indexed=true;
    }

    public void apply(AssistantHistoryOutboxRepository.Event event) {
        indexes();
        try {
            var conversations=mongo.getCollection("chat_conversations");
            var owner=and(eq("_id",event.conversationId()),eq("userId",event.userId()));
            if (json.readTree(event.payload()).path("deleted").asBoolean(false)) {
                conversations.updateOne(owner,new Document("$set",new Document("deleted",true))
                        .append("$unset",new Document("title","").append("messageCount","")),new UpdateOptions().upsert(true));
                mongo.getCollection("chat_messages").deleteMany(and(eq("userId",event.userId()),eq("conversationId",event.conversationId())));
                return;
            }
            if (conversations.find(and(owner,eq("deleted",true))).first()!=null) return;
            AssistantConversation state=json.readValue(event.payload(),AssistantConversation.class);
            var entries=state.messages();
            Date timestamp=Date.from(event.createdAt().toInstant(ZoneOffset.UTC));
            var writes=new ArrayList<WriteModel<Document>>();
            for (int i=0;i<entries.size();i++) {
                var entry=entries.get(i);
                var doc=Document.parse(json.writeValueAsString(entry));
                doc.put("_id",entry.id()); doc.put("userId",event.userId()); doc.put("conversationId",event.conversationId());
                doc.put("sequence",event.id()*100+i); doc.put("createdAt",timestamp);
                writes.add(new UpdateOneModel<>(and(eq("_id",entry.id()),eq("userId",event.userId()),eq("conversationId",event.conversationId())),
                        new Document("$setOnInsert",doc),new UpdateOptions().upsert(true)));
            }
            if (!writes.isEmpty()) mongo.getCollection("chat_messages").bulkWrite(writes,new BulkWriteOptions().ordered(true));
            conversations.updateOne(owner,new Document("$setOnInsert",new Document("title","Cuộc trò chuyện mới")
                    .append("createdAt",timestamp).append("updatedAt",timestamp).append("revision",-1L).append("messageCount",0L)),new UpdateOptions().upsert(true));
            String title=entries.stream().filter(e -> "user".equals(e.role())).map(AssistantConversation.Entry::content)
                    .filter(s -> !s.isBlank()).findFirst().orElse("");
            if (!title.isEmpty()) conversations.updateOne(and(owner,eq("title","Cuộc trò chuyện mới")),
                    new Document("$set",new Document("title",title.substring(0,Math.min(80,title.length())))));
            long count=mongo.getCollection("chat_messages").countDocuments(and(eq("userId",event.userId()),eq("conversationId",event.conversationId())));
            conversations.updateOne(and(owner,lt("revision",event.revision())),new Document("$set",new Document("updatedAt",timestamp)
                    .append("revision",event.revision()).append("messageCount",count)));
        } catch (com.fasterxml.jackson.core.JsonProcessingException error) { throw new IllegalStateException("Không đọc được sự kiện lưu lịch sử.",error); }
    }

    public List<Summary> conversations(long userId) {
        indexes();
        var rows=mongo.getCollection("chat_conversations").find(and(eq("userId",userId),ne("deleted",true))).sort(orderBy(descending("updatedAt"),descending("_id"))).into(new ArrayList<>());
        return rows.stream().map(d -> new Summary(d.getString("_id"),d.getString("title"),d.getDate("createdAt"),d.getDate("updatedAt"),
                ((Number)d.get("messageCount")).longValue())).toList();
    }

    public Page page(long userId,String conversationId,Long before) {
        indexes();
        var filter=and(eq("userId",userId),eq("conversationId",conversationId));
        if (before!=null) filter=and(filter,lt("sequence",before));
        var rows=mongo.getCollection("chat_messages").find(filter).sort(descending("sequence")).limit(21).into(new ArrayList<>());
        boolean more=rows.size()>20;
        if (more) rows.removeLast();
        Collections.reverse(rows);
        var messages=rows.stream().map(d -> {
            var copy=new Document(d); for (String field:List.of("_id","userId","conversationId","sequence","createdAt")) copy.remove(field);
            try { return json.readValue(copy.toJson(),AssistantConversation.Entry.class); }
            catch (com.fasterxml.jackson.core.JsonProcessingException error) { throw new IllegalStateException("Không đọc được tin nhắn.",error); }
        }).toList();
        return new Page(messages,rows.isEmpty()?null:rows.getFirst().get("sequence").toString(),more);
    }
}
