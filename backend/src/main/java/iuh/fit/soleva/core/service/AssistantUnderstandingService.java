package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.repository.InteractionRepository;
import org.springframework.stereotype.Service;
import org.springframework.dao.DataAccessException;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

@Service
public class AssistantUnderstandingService {
    private final InteractionRepository interactions;
    public AssistantUnderstandingService(InteractionRepository interactions) { this.interactions = interactions; }

    public record Understanding(String status, List<Map<String, Object>> interests) {
        public String searchHint() {
            return interests.stream().limit(3).map(p -> String.valueOf(p.get("categoryName")))
                    .distinct().collect(java.util.stream.Collectors.joining(", "));
        }
    }

    public Understanding understand(long userId) {
        try {
            var rows = interactions.interests(userId, LocalDateTime.now(ZoneOffset.UTC).minusDays(30));
            return new Understanding(rows.isEmpty() ? "NO_HISTORY" : "AVAILABLE", rows);
        } catch (DataAccessException exception) {
            // Missing tracking migration must not break the otherwise working chatbot.
            return new Understanding("UNAVAILABLE", List.of());
        }
    }
}
