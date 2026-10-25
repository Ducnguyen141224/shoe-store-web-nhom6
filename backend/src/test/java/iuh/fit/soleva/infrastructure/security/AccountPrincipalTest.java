package iuh.fit.soleva.infrastructure.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import iuh.fit.soleva.core.entity.Role;
import iuh.fit.soleva.core.entity.UserAccount;
import iuh.fit.soleva.core.repository.UserRepository;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AccountPrincipalTest {
    @Test
    void lockedAccountCannotAuthenticate() {
        Role role = new Role();
        role.setCode("CUSTOMER");
        UserAccount user = new UserAccount();
        user.setId(7L);
        user.setRole(role);
        user.setStatus("LOCKED");
        user.setNormalizedEmail("nam@example.com");
        AccountPrincipal principal = AccountPrincipal.from(user);
        assertFalse(principal.isEnabled());
        assertFalse(principal.isAccountNonLocked());
    }

    @Test
    void changedSecurityVersionRevokesExistingSession() throws Exception {
        UserRepository users = mock(UserRepository.class);
        UserAccount user = new UserAccount();
        user.setId(7L);
        user.setStatus("ACTIVE");
        user.setSecurityVersion(2);
        when(users.findById(7L)).thenReturn(Optional.of(user));
        AccountPrincipal old = new AccountPrincipal(7L, "nam@example.com", "hash",
                "CUSTOMER", "ACTIVE", 1);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(old, null, old.getAuthorities()));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.getSession(true);
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);
        try {
            new AccountSessionFilter(users, new SecurityErrorWriter(new ObjectMapper()))
                    .doFilter(request, response, chain);
            assertEquals(401, response.getStatus());
            assertNull(request.getSession(false));
            verifyNoInteractions(chain);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
