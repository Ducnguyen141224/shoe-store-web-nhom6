package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.dto.AuthDtos.LoginRequest;
import iuh.fit.soleva.core.dto.AuthDtos.UserView;
import iuh.fit.soleva.core.service.AccountService;
import iuh.fit.soleva.core.service.RegistrationOtpService;
import iuh.fit.soleva.core.service.WishlistService;
import iuh.fit.soleva.core.service.CartSessionService;
import iuh.fit.soleva.infrastructure.security.AccountPrincipal;
import iuh.fit.soleva.infrastructure.security.AuthenticationRateLimiter;
import iuh.fit.soleva.presentation.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AuthControllerTest {
    @Test
    void loginRotatesSessionIdAndKeepsCartAttribute() {
        AccountService accounts = mock(AccountService.class);
        AuthenticationManager manager = mock(AuthenticationManager.class);
        AccountPrincipal principal = new AccountPrincipal(7L, "nam@example.com", "hash",
                "CUSTOMER", "ACTIVE", 0);
        when(manager.authenticate(any())).thenReturn(new UsernamePasswordAuthenticationToken(
                principal, null, principal.getAuthorities()));
        when(accounts.me(7L)).thenReturn(new UserView("7", "Nam", "nam@example.com",
                null, null, null, "CUSTOMER", "ACTIVE", "NEW", true));
        AuthController controller = new AuthController(accounts, mock(RegistrationOtpService.class), manager,
                new HttpSessionSecurityContextRepository(), new HttpSessionCsrfTokenRepository(),
                new AuthenticationRateLimiter(),mock(WishlistService.class),new CartSessionService());
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.getSession(true).setAttribute("cart", "existing-cart");
        String oldSessionId = request.getSession().getId();
        try {
            controller.login(new LoginRequest("nam@example.com", "password"), request,
                    new MockHttpServletResponse());
            assertNotEquals(oldSessionId, request.getSession().getId());
            assertEquals("existing-cart", request.getSession().getAttribute("cart"));
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void wrongPasswordReturnsGenericErrorAndCountsTowardLimit() {
        AccountService accounts = mock(AccountService.class);
        AuthenticationManager manager = mock(AuthenticationManager.class);
        when(manager.authenticate(any())).thenThrow(new BadCredentialsException("wrong"));
        AuthenticationRateLimiter limiter = new AuthenticationRateLimiter();
        AuthController controller = new AuthController(accounts, mock(RegistrationOtpService.class), manager,
                new HttpSessionSecurityContextRepository(), new HttpSessionCsrfTokenRepository(), limiter,mock(WishlistService.class),new CartSessionService());
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        for (int i = 0; i < 5; i++) {
            ApiException error = assertThrows(ApiException.class, () -> controller.login(
                    new LoginRequest("Nam@Example.COM", "wrong"), request, response));
            assertEquals("BAD_CREDENTIALS", error.getCode());
        }
        assertEquals("RATE_LIMITED", assertThrows(ApiException.class, () -> controller.login(
                new LoginRequest("nam@example.com", "wrong"), request, response)).getCode());
        verifyNoInteractions(accounts);
    }
}
