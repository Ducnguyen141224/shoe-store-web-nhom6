package iuh.fit.soleva.infrastructure.mail;

import iuh.fit.soleva.core.dto.AuthDtos.PageResponse;
import iuh.fit.soleva.core.entity.EmailOutbox;
import iuh.fit.soleva.core.repository.EmailOutboxRepository;
import iuh.fit.soleva.presentation.exception.ApiException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

@Service
public class EmailDeliveryStore {
    private final EmailOutboxRepository outbox;

    public EmailDeliveryStore(EmailOutboxRepository outbox) { this.outbox = outbox; }

    public record Delivery(Long id, String templateCode, String recipientEmail, String payload) { }

    public record DeliveryView(String id, String templateCode, String recipientEmail,
                               String status, int attempts, LocalDateTime nextAttemptAt,
                               String lastError, LocalDateTime createdAt) {
        static DeliveryView from(EmailOutbox message) {
            return new DeliveryView(String.valueOf(message.getId()), message.getTemplateCode(),
                    message.getRecipientEmail(), message.getStatus(), message.getAttempts(),
                    message.getNextAttemptAt(), message.getLastError(), message.getCreatedAt());
        }
    }

    @Transactional(readOnly = true)
    public PageResponse<DeliveryView> list(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "BAD_PAGE", "Trang hoặc số bản ghi không hợp lệ.");
        }
        Page<EmailOutbox> result = outbox.findAll(PageRequest.of(page, size,
                Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by("id"))));
        return new PageResponse<>(result.map(DeliveryView::from).getContent(), page, size,
                result.getTotalElements(), result.getTotalPages());
    }

    @Transactional
    public List<Delivery> claimDue() {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        return outbox.findDue(now, PageRequest.of(0, 10)).stream().map(message -> {
            message.setStatus("SENDING");
            message.setAttempts(message.getAttempts() + 1);
            message.setNextAttemptAt(now.plusMinutes(5));
            return new Delivery(message.getId(), message.getTemplateCode(),
                    message.getRecipientEmail(), message.getPayload());
        }).toList();
    }

    @Transactional
    public void sent(Long id) {
        EmailOutbox message = outbox.findById(id).orElseThrow();
        message.setStatus("SENT");
        message.setSentAt(LocalDateTime.now(ZoneOffset.UTC));
        message.setLastError(null);
    }

    @Transactional
    public void failed(Long id, Exception error) {
        EmailOutbox message = outbox.findById(id).orElseThrow();
        message.setLastError(error.getClass().getSimpleName());
        message.setStatus(message.getAttempts() >= 5 ? "FAILED" : "PENDING");
        long delayMinutes = Math.min(60, 1L << Math.min(message.getAttempts(), 6));
        message.setNextAttemptAt(LocalDateTime.now(ZoneOffset.UTC).plusMinutes(delayMinutes));
    }

    @Transactional
    public void retireNewsletter(Long id) {
        EmailOutbox message = outbox.findById(id).orElseThrow();
        message.setStatus("FAILED");
        message.setLastError("NEWSLETTER_REMOVED");
    }

    @Transactional
    public void retry(Long id) {
        EmailOutbox message = outbox.findById(id).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "EMAIL_NOT_FOUND", "Không tìm thấy email."));
        if (!"FAILED".equals(message.getStatus())) throw new ApiException(HttpStatus.CONFLICT,
                "EMAIL_NOT_FAILED", "Chỉ gửi lại email đã thất bại.");
        message.setStatus("PENDING");
        message.setAttempts(0);
        message.setLastError(null);
        message.setNextAttemptAt(LocalDateTime.now(ZoneOffset.UTC));
    }
}
