package iuh.fit.soleva.infrastructure.mail;

import iuh.fit.soleva.core.entity.EmailOutbox;
import iuh.fit.soleva.core.repository.EmailOutboxRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.*;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import java.time.Clock;

@Component @ConditionalOnProperty(name="soleva.mail.enabled",havingValue="true")
public class OutboxWorker {
    private final EmailOutboxRepository emails;
    private final JavaMailSender mail;
    private final Clock clock;
    private final String from;
    public OutboxWorker(EmailOutboxRepository emails,JavaMailSender mail,Clock clock,@Value("${soleva.mail.from}") String from) {
        this.emails=emails; this.mail=mail; this.clock=clock; this.from=from;
    }
    @Scheduled(fixedDelayString="${soleva.mail.poll-delay-ms:15000}") @Transactional
    public void deliver() {
        for(EmailOutbox email:emails.findTop10ByStatusAndNextAttemptAtLessThanEqualOrderById("PENDING",clock.instant())) {
            try {
                SimpleMailMessage message=new SimpleMailMessage(); message.setFrom(from); message.setTo(email.recipient);
                message.setSubject(email.subject); message.setText(email.body); mail.send(message); email.status="SENT";
                // Remove token-bearing payload once delivered.
                email.body="[delivered]";
            } catch(MailException ex) {
                email.attempts++; email.status=email.attempts>=5 ? "FAILED" : "PENDING";
                email.nextAttemptAt=clock.instant().plusSeconds(30L << email.attempts);
            }
        }
    }
}
