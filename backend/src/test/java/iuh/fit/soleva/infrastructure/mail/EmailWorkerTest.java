package iuh.fit.soleva.infrastructure.mail;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class EmailWorkerTest {
    @Test
    void smtpFailureIsRecordedWithoutStoppingWorker() {
        EmailDeliveryStore store = mock(EmailDeliveryStore.class);
        JavaMailSender mail = mock(JavaMailSender.class);
        TokenPayloadCipher cipher = mock(TokenPayloadCipher.class);
        when(store.claimDue()).thenReturn(List.of(new EmailDeliveryStore.Delivery(
                12L, "REGISTRATION", "nam@example.com", "{\"fullName\":\"Nam\"}")));
        doThrow(new MailSendException("SMTP unavailable"))
                .when(mail).send(any(SimpleMailMessage.class));

        EmailWorker worker = new EmailWorker(store, mail, new ObjectMapper(), cipher,
                "noreply@example.com");
        assertDoesNotThrow(worker::deliver);
        verify(store).failed(eq(12L), isA(MailSendException.class));
        verify(store, never()).sent(anyLong());
    }
}
