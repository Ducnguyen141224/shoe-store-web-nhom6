package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.entity.EmailOutbox;
import iuh.fit.soleva.core.repository.EmailOutboxRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.time.Clock;

@Service
public class OutboxService {
    private final EmailOutboxRepository emails;
    private final Clock clock;
    public OutboxService(EmailOutboxRepository emails,Clock clock) { this.emails=emails; this.clock=clock; }
    @Transactional(propagation=Propagation.MANDATORY)
    public void enqueue(String recipient,String subject,String body) {
        EmailOutbox email=new EmailOutbox(); email.recipient=recipient; email.subject=subject;
        email.body=body; email.nextAttemptAt=clock.instant(); emails.save(email);
    }
}
