package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.repository.AssistantHistoryRepository;
import iuh.fit.soleva.core.service.AssistantHistoryService;
import iuh.fit.soleva.infrastructure.security.UserIdPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.constraints.Positive;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/assistant/history")
@org.springframework.validation.annotation.Validated
public class AssistantHistoryController {
    private final AssistantHistoryService history;
    public AssistantHistoryController(AssistantHistoryService history) { this.history=history; }
    @GetMapping("/current")
    public AssistantHistoryService.View current(@AuthenticationPrincipal UserIdPrincipal user) { return history.current(user.getUserId()); }
    @GetMapping("/conversations")
    public List<AssistantHistoryRepository.Summary> list(@AuthenticationPrincipal UserIdPrincipal user) { return history.list(user.getUserId()); }
    @PostMapping("/conversations")
    public AssistantHistoryService.View start(@AuthenticationPrincipal UserIdPrincipal user) { return history.start(user.getUserId()); }
    @PostMapping("/conversations/{id}/activate")
    public AssistantHistoryService.View activate(@AuthenticationPrincipal UserIdPrincipal user,@PathVariable UUID id) { return history.activate(user.getUserId(),id.toString()); }
    @DeleteMapping("/conversations/{id}")
    public AssistantHistoryService.View delete(@AuthenticationPrincipal UserIdPrincipal user,@PathVariable UUID id) { return history.delete(user.getUserId(),id.toString()); }
    @GetMapping("/conversations/{id}/messages")
    public AssistantHistoryRepository.Page older(@AuthenticationPrincipal UserIdPrincipal user,@PathVariable UUID id,@RequestParam @Positive long before) {
        return history.older(user.getUserId(),id.toString(),before);
    }
}
