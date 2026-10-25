package iuh.fit.soleva.core.service;
import com.fasterxml.jackson.databind.ObjectMapper;
import iuh.fit.soleva.core.entity.EmailOutbox;
import iuh.fit.soleva.core.repository.EmailOutboxRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.time.*;
import java.util.*;
@Service @RequiredArgsConstructor
public class OutboxService {
 private final EmailOutboxRepository emails;
 private final ObjectMapper json;
 @Transactional(propagation=Propagation.MANDATORY)
 public void enqueue(String recipient,String subject,String body) {
   var email=new EmailOutbox(); email.setEventKey("engagement-"+UUID.randomUUID());
   email.setRecipientEmail(recipient); email.setTemplateCode("ENGAGEMENT");
   try { email.setPayload(json.writeValueAsString(Map.of("subject",subject,"body",body))); }
   catch(com.fasterxml.jackson.core.JsonProcessingException e) { throw new IllegalStateException(e); }
   email.setNextAttemptAt(LocalDateTime.now(ZoneOffset.UTC)); emails.save(email);
 }
}
