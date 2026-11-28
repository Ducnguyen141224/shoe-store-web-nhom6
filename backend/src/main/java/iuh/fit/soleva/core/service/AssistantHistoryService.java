package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.*;
import iuh.fit.soleva.core.model.AssistantConversation;
import iuh.fit.soleva.core.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.util.List;

@Service
public class AssistantHistoryService {
    private final AssistantMemoryRepository memory;
    private final AssistantHistoryRepository history;
    private final AssistantHistoryOutboxRepository outbox;
    public AssistantHistoryService(AssistantMemoryRepository memory,AssistantHistoryRepository history,AssistantHistoryOutboxRepository outbox) {
        this.memory=memory; this.history=history; this.outbox=outbox;
    }
    public record View(String id,long revision,List<AssistantConversation.Entry> messages,List<AssistantProduct> latestProducts,
                       AssistantOrderSelection orderSelection,String before,boolean hasMore,boolean historyReady) { }

    public synchronized boolean flush(Long userId) {
        try {
            for (var event:outbox.pending(userId)) {
                try { history.apply(event); outbox.delivered(event.id()); }
                catch (RuntimeException error) { outbox.failed(event.id()); return false; }
            }
            return outbox.pending(userId).isEmpty();
        } catch (RuntimeException error) { return false; }
    }
    public void poll() { if (outbox.due()) flush(null); }

    public View current(long userId) {
        var snapshot=memory.load(userId,false);
        boolean ready=flush(userId);
        var state=snapshot.state();
        if (ready) {
            try {
                var page=history.page(userId,snapshot.conversationId(),null);
                return new View(snapshot.conversationId(),snapshot.revision(),page.messages(),state.latestProducts(),state.orderSelection(),page.before(),page.hasMore(),true);
            } catch (RuntimeException unavailable) { ready=false; }
        }
        return new View(snapshot.conversationId(),snapshot.revision(),state.messages(),state.latestProducts(),state.orderSelection(),null,false,ready);
    }
    public List<AssistantHistoryRepository.Summary> list(long userId) {
        memory.load(userId,false);
        if (!flush(userId)) throw unavailable();
        try { return history.conversations(userId); }
        catch (RuntimeException error) { throw unavailable(); }
    }
    public View start(long userId) { memory.start(userId); return current(userId); }
    public View activate(long userId,String id) { memory.activate(userId,id); return current(userId); }
    public View delete(long userId,String id) { memory.delete(userId,id); return current(userId); }
    public AssistantHistoryRepository.Page older(long userId,String id,long before) {
        if (!memory.owns(userId,id)) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Không tìm thấy cuộc trò chuyện.");
        if (!flush(userId)) throw unavailable();
        try { return history.page(userId,id,before); }
        catch (RuntimeException error) { throw unavailable(); }
    }
    private ResponseStatusException unavailable() {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Chưa kết nối được kho lịch sử. Tin mới được giữ trong hàng đợi; vui lòng thử lại.");
    }
}
