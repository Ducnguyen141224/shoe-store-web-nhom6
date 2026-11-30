package iuh.fit.soleva.infrastructure.mail;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class EmailWorkerTest {
    @Test
    void pausedOutboxDoesNotClaimOrSendQueuedMail() {
        EmailDeliveryStore store = mock(EmailDeliveryStore.class);
        JavaMailSender mail = mock(JavaMailSender.class);
        EmailWorker worker = new EmailWorker(store, mail, new ObjectMapper(),
                mock(TokenPayloadCipher.class), "noreply@example.com");
        org.springframework.test.util.ReflectionTestUtils.setField(worker, "outboxEnabled", false);

        worker.deliver();

        verifyNoInteractions(store, mail);
    }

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

    @Test
    void retiredNewsletterIsNotSentAndOrderCreatedStillIncludesRecipientName() {
        EmailDeliveryStore store = mock(EmailDeliveryStore.class);
        JavaMailSender mail = mock(JavaMailSender.class);
        TokenPayloadCipher cipher = mock(TokenPayloadCipher.class);
        when(store.claimDue()).thenReturn(List.of(
                new EmailDeliveryStore.Delivery(1L, "ENGAGEMENT", "a@example.com",
                        "{\"subject\":\"Ưu đãi cuối tuần\",\"body\":\"Nội dung\"}"),
                new EmailDeliveryStore.Delivery(2L, "ORDER_CREATED", "b@example.com",
                        "{\"fullName\":\"Nguyễn Minh Anh\",\"orderCode\":\"SLV-123\",\"totalAmount\":\"1490000\"}")
        ));

        EmailWorker worker = new EmailWorker(store, mail, new ObjectMapper(), cipher, "noreply@example.com");
        worker.deliver();

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mail).send(captor.capture());
        verify(store).retireNewsletter(1L);
        verify(store, never()).sent(1L);
        List<SimpleMailMessage> sent = captor.getAllValues();
        assertEquals("SOLEVA xác nhận đơn hàng", sent.get(0).getSubject());
        assertTrue(sent.get(0).getText().contains("Xin chào Nguyễn Minh Anh,"));
    }
}
