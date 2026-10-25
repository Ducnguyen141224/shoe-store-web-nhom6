package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.repository.EmailOutboxRepository;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.*;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/** Local/admin only: lets developers test confirmation links without SMTP. */
@Profile("local") @RestController @RequestMapping("/api/v1/dev/mail")
public class LocalMailController {
    public record MailPreview(String id,String recipient,String subject,String body,String status) { }
    private final EmailOutboxRepository emails;
    public LocalMailController(EmailOutboxRepository emails) { this.emails=emails; }
    @GetMapping public List<MailPreview> list() {
        return emails.findAll(PageRequest.of(0,20,Sort.by(Sort.Direction.DESC,"id"))).stream()
                .map(e -> new MailPreview(e.id.toString(),e.recipient,e.subject,e.body,e.status)).toList();
    }
}
