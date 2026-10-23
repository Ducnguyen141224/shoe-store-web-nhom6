package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.entity.PasswordActionToken;
import iuh.fit.soleva.core.entity.UserAccount;
import iuh.fit.soleva.core.repository.PasswordActionTokenRepository;
import iuh.fit.soleva.presentation.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ActionTokenServiceTest {
    @Mock PasswordActionTokenRepository repository;
    @Mock NotificationService notifications;
    @InjectMocks ActionTokenService service;

    @Test
    void tokenIsStoredAsHashAndCannotBeReused() {
        UserAccount user = new UserAccount();
        user.setId(9L);
        when(repository.findByUserIdAndPurposeAndUsedAtIsNull(9L, "RESET_PASSWORD"))
                .thenReturn(List.of());
        service.issue(user, "RESET_PASSWORD", null, "nam@example.com", Duration.ofMinutes(30));

        ArgumentCaptor<PasswordActionToken> saved = ArgumentCaptor.forClass(PasswordActionToken.class);
        ArgumentCaptor<String> raw = ArgumentCaptor.forClass(String.class);
        verify(repository).saveAndFlush(saved.capture());
        verify(notifications).queueAction(eq(saved.getValue()), raw.capture(), eq("nam@example.com"));
        assertEquals(64, saved.getValue().getTokenHash().length());
        assertNotEquals(saved.getValue().getTokenHash(), raw.getValue());
        when(repository.findByTokenHashAndPurpose(saved.getValue().getTokenHash(), "RESET_PASSWORD"))
                .thenReturn(Optional.of(saved.getValue()));

        assertSame(saved.getValue(), service.consume(raw.getValue(), "RESET_PASSWORD"));
        assertThrows(ApiException.class, () -> service.consume(raw.getValue(), "RESET_PASSWORD"));
    }

    @Test
    void expiredTokenIsRejected() {
        PasswordActionToken token = new PasswordActionToken();
        token.setExpiresAt(LocalDateTime.now(ZoneOffset.UTC).minusSeconds(1));
        when(repository.findByTokenHashAndPurpose(anyString(), eq("CHANGE_EMAIL")))
                .thenReturn(Optional.of(token));
        assertThrows(ApiException.class, () -> service.consume("expired", "CHANGE_EMAIL"));
        assertNull(token.getUsedAt());
    }
}
