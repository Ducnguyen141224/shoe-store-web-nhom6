package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.AuthDtos.*;
import iuh.fit.soleva.core.entity.Role;
import iuh.fit.soleva.core.entity.PasswordActionToken;
import iuh.fit.soleva.core.entity.UserAccount;
import iuh.fit.soleva.core.repository.RoleRepository;
import iuh.fit.soleva.core.repository.UserRepository;
import iuh.fit.soleva.presentation.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {
    @Mock UserRepository users;
    @Mock RoleRepository roles;
    @Mock PasswordEncoder passwords;
    @Mock NotificationService notifications;
    @Mock ActionTokenService tokens;
    @InjectMocks AccountService accounts;

    @Test
    void registrationNormalizesEmailHashesPasswordAndQueuesWelcome() {
        Role customer = new Role();
        customer.setCode("CUSTOMER");
        when(roles.findByCode("CUSTOMER")).thenReturn(Optional.of(customer));
        when(passwords.encode("eight-char-pass")).thenReturn("bcrypt-hash");
        UserView result = accounts.register(new RegisterRequest("Nguyễn Văn Nam", "Nam@Example.COM",
                "0901234567", "eight-char-pass", "eight-char-pass"));

        ArgumentCaptor<UserAccount> saved = ArgumentCaptor.forClass(UserAccount.class);
        verify(users).saveAndFlush(saved.capture());
        verify(notifications).queueWelcome(saved.getValue());
        assertEquals("nam@example.com", saved.getValue().getNormalizedEmail());
        assertEquals("bcrypt-hash", saved.getValue().getPasswordHash());
        assertNull(saved.getValue().getAddress());
        assertEquals("CUSTOMER", result.role());
        assertEquals("ACTIVE", result.status());
        assertTrue(result.hasPassword());
    }

    @Test
    void registrationRejectsCaseInsensitiveDuplicate() {
        when(users.existsByNormalizedEmail("nam@example.com")).thenReturn(true);
        ApiException error = assertThrows(ApiException.class, () -> accounts.register(
                new RegisterRequest("Nguyễn Văn Nam", "NAM@EXAMPLE.COM", "0901234567",
                        "eight-char-pass", "eight-char-pass")));
        assertEquals("EMAIL_EXISTS", error.getCode());
        verify(users, never()).saveAndFlush(any());
    }

    @Test
    void passwordChangeRequiresCurrentPasswordAndRevokesSessions() {
        UserAccount user = new UserAccount();
        user.setPasswordHash("old-hash");
        user.setSecurityVersion(2);
        when(users.findById(7L)).thenReturn(Optional.of(user));
        when(passwords.matches("old-password", "old-hash")).thenReturn(true);
        when(passwords.encode("new-password")).thenReturn("new-hash");

        accounts.changePassword(7L, new PasswordChangeRequest("old-password", "new-password", "new-password"));
        assertEquals("new-hash", user.getPasswordHash());
        assertEquals(3, user.getSecurityVersion());
        assertThrows(ApiException.class, () -> accounts.changePassword(7L,
                new PasswordChangeRequest("wrong", "another-pass", "another-pass")));
        assertEquals(3, user.getSecurityVersion());
    }

    @Test
    void passwordChangeRejectsReusingCurrentPasswordWithoutRevokingSessions() {
        UserAccount user = new UserAccount();
        user.setPasswordHash("old-hash");
        user.setSecurityVersion(2);
        when(users.findById(7L)).thenReturn(Optional.of(user));
        when(passwords.matches("old-password", "old-hash")).thenReturn(true);

        ApiException error = assertThrows(ApiException.class, () -> accounts.changePassword(7L,
                new PasswordChangeRequest("old-password", "old-password", "old-password")));

        assertEquals("PASSWORD_UNCHANGED", error.getCode());
        assertEquals("old-hash", user.getPasswordHash());
        assertEquals(2, user.getSecurityVersion());
        verify(passwords, never()).encode(anyString());
    }

    @Test
    void googleOnlyAccountCreatesFirstPasswordThroughEmailToken() {
        Role customer = new Role();
        customer.setCode("CUSTOMER");
        UserAccount user = new UserAccount();
        user.setRole(customer);
        user.setStatus("ACTIVE");
        user.setEmail("google@example.com");
        user.setSecurityVersion(2);
        assertFalse(AccountService.view(user).hasPassword());

        when(users.findByNormalizedEmail("google@example.com")).thenReturn(Optional.of(user));
        accounts.forgotPassword("Google@Example.com");
        verify(tokens).issue(user, "RESET_PASSWORD", null, "google@example.com", Duration.ofMinutes(30));

        when(users.findById(7L)).thenReturn(Optional.of(user));
        ApiException error = assertThrows(ApiException.class, () -> accounts.changePassword(7L,
                new PasswordChangeRequest("google-password", "new-password", "new-password")));
        assertEquals("PASSWORD_NOT_SET", error.getCode());
        verify(passwords, never()).matches(anyString(), anyString());

        PasswordActionToken token = new PasswordActionToken();
        token.setUser(user);
        when(tokens.consume("email-token", "RESET_PASSWORD")).thenReturn(token);
        when(passwords.encode("new-password")).thenReturn("bcrypt-hash");
        accounts.resetPassword(new ResetPasswordRequest("email-token", "new-password", "new-password"));

        assertEquals("bcrypt-hash", user.getPasswordHash());
        assertTrue(AccountService.view(user).hasPassword());
        assertEquals(3, user.getSecurityVersion());
    }

    @Test
    void invitedCustomerCanEditNameWithoutAddingOptionalContactFields() {
        Role customer = new Role();
        customer.setCode("CUSTOMER");
        UserAccount user = new UserAccount();
        user.setRole(customer);
        user.setFullName("Tên cũ");
        when(users.findById(7L)).thenReturn(Optional.of(user));

        UserView view = accounts.updateProfile(7L,
                new ProfileUpdateRequest("Tên mới", "", "", null));
        assertEquals("Tên mới", view.fullName());
        assertNull(view.phone());
        assertNull(view.address());
    }
}
