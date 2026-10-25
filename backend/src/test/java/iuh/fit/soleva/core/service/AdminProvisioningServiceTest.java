package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.entity.Role;
import iuh.fit.soleva.core.entity.UserAccount;
import iuh.fit.soleva.core.repository.RoleRepository;
import iuh.fit.soleva.core.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminProvisioningServiceTest {
    @Mock UserRepository users;
    @Mock RoleRepository roles;
    @Mock PasswordEncoder passwords;
    @InjectMocks AdminProvisioningService service;

    @Test
    void createsOnlyNewAdminWithEncodedPassword() {
        Role admin = new Role();
        admin.setCode("ADMIN");
        when(roles.findByCode("ADMIN")).thenReturn(Optional.of(admin));
        when(passwords.encode("secure-pass")).thenReturn("bcrypt-hash");

        service.create("ADMIN1@gmail.com", "admin1", "secure-pass");
        ArgumentCaptor<UserAccount> saved = ArgumentCaptor.forClass(UserAccount.class);
        verify(users).saveAndFlush(saved.capture());
        assertEquals("admin1@gmail.com", saved.getValue().getNormalizedEmail());
        assertEquals("ADMIN", saved.getValue().getRole().getCode());
        assertEquals("bcrypt-hash", saved.getValue().getPasswordHash());
        assertEquals("ACTIVE", saved.getValue().getStatus());
    }

    @Test
    void refusesToPromoteExistingEmail() {
        when(users.existsByNormalizedEmail("admin1@gmail.com")).thenReturn(true);
        assertThrows(IllegalArgumentException.class, () ->
                service.create("admin1@gmail.com", "admin1", "secure-pass"));
        verify(users, never()).saveAndFlush(any());
    }
}
