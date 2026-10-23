package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.entity.*;
import iuh.fit.soleva.core.repository.*;
import iuh.fit.soleva.presentation.exception.ApiException;
import org.junit.jupiter.api.Test;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class SocialAccountServiceTest {
    private final UserRepository users = mock(UserRepository.class);
    private final RoleRepository roles = mock(RoleRepository.class);
    private final ExternalIdentityRepository identities = mock(ExternalIdentityRepository.class);
    private final NotificationService notifications = mock(NotificationService.class);
    private final SocialAccountService service = new SocialAccountService(users, roles, identities, notifications);

    @Test
    void existingEmailRequiresExplicitLink() {
        when(users.existsByNormalizedEmail("nam@example.com")).thenReturn(true);
        ApiException error = assertThrows(ApiException.class, () ->
                service.loginOrRegister("google", "google-sub", "nam@example.com", "Nam"));
        assertEquals("SOCIAL_LINK_REQUIRED", error.getCode());
        verify(users, never()).saveAndFlush(any());
        verify(identities, never()).saveAndFlush(any());
    }

    @Test
    void newGoogleAccountStartsWithoutPasswordOrPhone() {
        Role customer = new Role();
        customer.setCode("CUSTOMER");
        when(roles.findByCode("CUSTOMER")).thenReturn(Optional.of(customer));
        when(users.saveAndFlush(any())).thenAnswer(call -> {
            UserAccount saved = call.getArgument(0);
            saved.setId(17L);
            return saved;
        });
        UserAccount user = service.loginOrRegister("google", "google-sub", "new@example.com", "New User");
        assertNull(user.getPhone());
        assertNull(user.getPasswordHash());
        assertEquals("CUSTOMER", user.getRole().getCode());
        verify(identities).saveAndFlush(argThat(identity ->
                "google".equals(identity.getProvider()) && "google-sub".equals(identity.getSubject())
                        && identity.getUser() == user));
    }

    @Test
    void cannotLinkProviderIdentityOwnedByAnotherUser() {
        UserAccount owner = new UserAccount();
        owner.setId(2L);
        UserAccount current = new UserAccount();
        current.setId(1L);
        current.setStatus("ACTIVE");
        when(users.findById(1L)).thenReturn(Optional.of(current));
        ExternalIdentity identity = new ExternalIdentity();
        identity.setUser(owner);
        when(identities.findByProviderAndSubject("google", "google-sub"))
                .thenReturn(Optional.of(identity));
        assertEquals("SOCIAL_ALREADY_LINKED", assertThrows(ApiException.class,
                () -> service.link(1L, 0, "google", "google-sub")).getCode());
        verify(identities, never()).saveAndFlush(any());
    }

    @Test
    void rejectsRemovedProvider() {
        ApiException error = assertThrows(ApiException.class, () ->
                service.loginOrRegister("facebook", "fb-sub", "new@example.com", "New User"));
        assertEquals("SOCIAL_PROVIDER_UNAVAILABLE", error.getCode());
        verifyNoInteractions(identities, users, roles);
    }
}
