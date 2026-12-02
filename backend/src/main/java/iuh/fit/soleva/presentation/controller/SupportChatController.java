package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.dto.SupportChatDtos.*;
import iuh.fit.soleva.core.service.SupportChatService;
import iuh.fit.soleva.core.service.SupportChatSseHub;
import iuh.fit.soleva.infrastructure.security.AccountPrincipal;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class SupportChatController {

    private final SupportChatService service;
    private final SupportChatSseHub sseHub;

    @GetMapping("/me/support-chat")
    public CustomerThreadView customerThread(
            @AuthenticationPrincipal AccountPrincipal user,
            @RequestParam(defaultValue = "100") int limit) {
        return service.getCustomerThread(user.id(), limit);
    }

    @GetMapping("/me/support-chat/unread-count")
    public CustomerUnreadCountView customerUnreadCount(@AuthenticationPrincipal AccountPrincipal user) {
        return service.getCustomerUnreadCount(user.id());
    }

    @PostMapping("/me/support-chat/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public MessageView sendCustomerMessage(
            @AuthenticationPrincipal AccountPrincipal user,
            @Valid @RequestBody SendCustomerMessageRequest request) {
        return service.sendCustomerMessage(user.id(), request);
    }

    @PostMapping("/me/support-chat/read")
    public ResponseEntity<ConversationSummaryView> markCustomerRead(@AuthenticationPrincipal AccountPrincipal user) {
        ConversationSummaryView summary = service.markCustomerRead(user.id());
        return summary == null ? ResponseEntity.noContent().build() : ResponseEntity.ok(summary);
    }

    @GetMapping(value = "/me/support-chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamCustomer(
            @AuthenticationPrincipal AccountPrincipal user,
            HttpServletResponse response) {
        configureSseHeaders(response);
        return sseHub.subscribeCustomer(user.id());
    }

    @GetMapping("/admin/support-chat/conversations")
    public List<ConversationSummaryView> adminConversations(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "false") boolean unreadOnly) {
        return service.listAdminConversations(q, unreadOnly);
    }

    @GetMapping("/admin/support-chat/unread-count")
    public AdminUnreadCountView adminUnreadCount() {
        return service.getAdminUnreadCount();
    }

    @GetMapping("/admin/support-chat/conversations/{conversationId}")
    public AdminConversationDetailView adminConversation(
            @PathVariable Long conversationId,
            @RequestParam(defaultValue = "100") int limit) {
        return service.getAdminConversation(conversationId, limit);
    }

    @PostMapping("/admin/support-chat/conversations/{conversationId}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public MessageView sendAdminMessage(
            @AuthenticationPrincipal AccountPrincipal admin,
            @PathVariable Long conversationId,
            @Valid @RequestBody SendAdminMessageRequest request) {
        return service.sendAdminMessage(admin.id(), conversationId, request);
    }

    @PostMapping("/admin/support-chat/conversations/{conversationId}/read")
    public ConversationSummaryView markAdminRead(@PathVariable Long conversationId) {
        return service.markAdminRead(conversationId);
    }

    @GetMapping(value = "/admin/support-chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamAdmin(HttpServletResponse response) {
        configureSseHeaders(response);
        return sseHub.subscribeAdmin();
    }

    private static void configureSseHeaders(HttpServletResponse response) {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-cache, no-transform");
        response.setHeader("X-Accel-Buffering", "no");
    }
}
