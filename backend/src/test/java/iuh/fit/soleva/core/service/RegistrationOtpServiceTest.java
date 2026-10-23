package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.AuthDtos.RegisterRequest;
import iuh.fit.soleva.core.entity.*;
import iuh.fit.soleva.core.repository.*;
import iuh.fit.soleva.infrastructure.mail.*;
import iuh.fit.soleva.presentation.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class RegistrationOtpServiceTest {
    private final RegistrationChallengeRepository challenges = mock(RegistrationChallengeRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final RoleRepository roles = mock(RoleRepository.class);
    private final TokenPayloadCipher cipher = mock(TokenPayloadCipher.class);
    private final RegistrationOtpMailer mailer = mock(RegistrationOtpMailer.class);
    private final NotificationService notifications = mock(NotificationService.class);
    private final RegistrationOtpService service = new RegistrationOtpService(challenges, users, roles,
            new BCryptPasswordEncoder(), cipher, mailer, notifications);

    @Test
    void sendsSixDigitCodeWithoutCreatingAccountThenCreatesAccountAfterCorrectCode() {
        RegisterRequest request = new RegisterRequest("Nguyễn Văn Nam", "Nam@Example.com", "0949296795",
                "some-pass-123", "some-pass-123");
        when(cipher.encrypt(anyString())).thenAnswer(call -> call.getArgument(0));
        when(cipher.decrypt(anyString())).thenAnswer(call -> call.getArgument(0));
        when(challenges.findByNormalizedEmail("nam@example.com"))
                .thenReturn(Optional.empty());
        service.begin(request);
        verify(mailer).send(eq("Nam@Example.com"), eq("Nguyễn Văn Nam"), matches("[0-9]{6}"));
        verifyNoInteractions(roles, notifications);
        verify(users, never()).saveAndFlush(any());

        RegistrationChallenge challenge = new RegistrationChallenge();
        challenge.setFullName("Nguyễn Văn Nam");
        challenge.setEmail("Nam@Example.com");
        challenge.setNormalizedEmail("nam@example.com");
        challenge.setPhone("0949296795");
        challenge.setPasswordHash("encoded-password");
        challenge.setEncryptedCode("123456");
        challenge.setExpiresAt(LocalDateTime.now(ZoneOffset.UTC).plusMinutes(5));
        when(challenges.findByNormalizedEmail("nam@example.com"))
                .thenReturn(Optional.of(challenge));
        Role customer = new Role();
        customer.setCode("CUSTOMER");
        when(roles.findByCode("CUSTOMER")).thenReturn(Optional.of(customer));
        when(users.saveAndFlush(any())).thenAnswer(call -> {
            UserAccount saved = call.getArgument(0);
            saved.setId(42L);
            return saved;
        });

        var result = service.verify("nam@example.com", "123456");
        assertEquals("42", result.id());
        assertEquals("nam@example.com", result.email().toLowerCase());
        assertEquals("CUSTOMER", result.role());
        verify(challenges).delete(challenge);
        verify(notifications).queueWelcome(any(UserAccount.class));
    }

    @Test
    void wrongCodesCountTowardFiveAttempts() {
        RegistrationChallenge challenge = new RegistrationChallenge();
        challenge.setNormalizedEmail("nam@example.com");
        challenge.setEncryptedCode("123456");
        challenge.setExpiresAt(LocalDateTime.now(ZoneOffset.UTC).plusMinutes(5));
        when(cipher.decrypt("123456")).thenReturn("123456");
        when(challenges.findByNormalizedEmail("nam@example.com"))
                .thenReturn(Optional.of(challenge));
        for (int i = 1; i <= 5; i++) {
            assertEquals("OTP_INVALID", assertThrows(ApiException.class,
                    () -> service.verify("nam@example.com", "000000")).getCode());
            assertEquals(i, challenge.getAttempts());
        }
        assertEquals("OTP_ATTEMPTS_EXCEEDED", assertThrows(ApiException.class,
                () -> service.verify("nam@example.com", "123456")).getCode());
        verify(users, never()).saveAndFlush(any());
    }

    @Test
    void duplicateEmailDoesNotSendCode() {
        when(users.existsByNormalizedEmail("nam@example.com")).thenReturn(true);
        RegisterRequest request = new RegisterRequest("Nam", "nam@example.com", "0949296795",
                "some-pass-123", "some-pass-123");
        assertEquals("EMAIL_EXISTS", assertThrows(ApiException.class,
                () -> service.begin(request)).getCode());
        verify(mailer, never()).send(anyString(), anyString(), anyString());
    }
}
