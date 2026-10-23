package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.dto.AuthDtos.*;
import iuh.fit.soleva.core.entity.EmailOutbox;
import iuh.fit.soleva.core.repository.EmailOutboxRepository;
import iuh.fit.soleva.infrastructure.mail.EmailDeliveryStore;
import iuh.fit.soleva.presentation.exception.ApiException;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/v1/admin/email-deliveries")
public class EmailAdminController {
    private final EmailOutboxRepository outbox;
    private final EmailDeliveryStore delivery;

    public EmailAdminController(EmailOutboxRepository outbox, EmailDeliveryStore delivery) {
        this.outbox = outbox;
        this.delivery = delivery;
    }

    public record DeliveryView(String id, String templateCode, String recipientEmail,
                               String status, int attempts, LocalDateTime nextAttemptAt,
                               String lastError, LocalDateTime createdAt) {
        static DeliveryView from(EmailOutbox message) {
            return new DeliveryView(String.valueOf(message.getId()), message.getTemplateCode(),
                    message.getRecipientEmail(), message.getStatus(), message.getAttempts(),
                    message.getNextAttemptAt(), message.getLastError(), message.getCreatedAt());
        }
    }

    @GetMapping
    public PageResponse<DeliveryView> list(@RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "20") int size) {
        if (page < 0 || size < 1 || size > 100) throw new ApiException(HttpStatus.BAD_REQUEST,
                "BAD_PAGE", "Trang hoặc số bản ghi không hợp lệ.");
        Page<EmailOutbox> result = outbox.findAll(PageRequest.of(page, size,
                Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by("id"))));
        return new PageResponse<>(result.map(DeliveryView::from).getContent(), page, size,
                result.getTotalElements(), result.getTotalPages());
    }

    @PostMapping("/{id}/retry")
    public MessageResponse retry(@PathVariable long id) {
        delivery.retry(id);
        return new MessageResponse("Email đã được xếp hàng gửi lại.");
    }
}
