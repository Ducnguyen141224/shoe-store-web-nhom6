package iuh.fit.soleva.infrastructure.security;

import iuh.fit.soleva.core.service.SocialAccountService;
import iuh.fit.soleva.presentation.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import java.util.Map;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SocialOAuthHandlerTest {
    @Test
    void googleLoginMergesGuestIntoSavedCartOnlyOnce() throws Exception {
        var json=new com.fasterxml.jackson.databind.ObjectMapper();
        var repository=mock(iuh.fit.soleva.core.repository.AccountCartRepository.class);
        var carts=new iuh.fit.soleva.core.service.AccountCartService(repository,json);
        var stored=new java.util.concurrent.atomic.AtomicReference<>(json.writeValueAsString(
                new iuh.fit.soleva.core.service.AccountCartService.Snapshot("account-cart",1,List.of(new iuh.fit.soleva.core.model.CheckoutCart.Line(10,2)),null)));
        when(repository.find(7L)).thenAnswer(call->stored.get());
        doAnswer(call->{stored.set(call.getArgument(1));return null;}).when(repository).save(eq(7L),anyString(),eq(true));
        var accounts=mock(SocialAccountService.class);
        var role=new iuh.fit.soleva.core.entity.Role();role.setCode("CUSTOMER");
        var account=new iuh.fit.soleva.core.entity.UserAccount();account.setId(7L);account.setRole(role);account.setNormalizedEmail("nam@example.com");
        when(accounts.loginOrRegister("google","google-sub","nam@example.com","Nam")).thenReturn(account);
        var handler=new SocialOAuthHandler(accounts,new HttpSessionSecurityContextRepository(),new HttpSessionCsrfTokenRepository(),"http://localhost:5173",carts);
        var request=new MockHttpServletRequest();
        var guest=iuh.fit.soleva.presentation.controller.OrderSessionController.cart(request.getSession(true));
        guest.lines=List.of(new iuh.fit.soleva.core.model.CheckoutCart.Line(10,3),new iuh.fit.soleva.core.model.CheckoutCart.Line(11,1));guest.version=2;
        var identity=new DefaultOAuth2User(List.of(),Map.of("sub","google-sub","name","Nam","email","nam@example.com","email_verified",true),"sub");
        var token=new OAuth2AuthenticationToken(identity,List.of(),"google");
        try {
            handler.onAuthenticationSuccess(request,new MockHttpServletResponse(),token);
            var merged=iuh.fit.soleva.presentation.controller.OrderSessionController.cart(request.getSession());
            assertEquals(List.of(new iuh.fit.soleva.core.model.CheckoutCart.Line(10,5),new iuh.fit.soleva.core.model.CheckoutCart.Line(11,1)),merged.lines);
            handler.onAuthenticationSuccess(request,new MockHttpServletResponse(),token);
            assertEquals(merged.lines,iuh.fit.soleva.presentation.controller.OrderSessionController.cart(request.getSession()).lines);
        } finally { SecurityContextHolder.clearContext(); }
    }

    @Test
    void duplicateEmailClearsTemporaryOAuthAuthenticationFromSession() throws Exception {
        SocialAccountService accounts = mock(SocialAccountService.class);
        when(accounts.loginOrRegister("google", "google-sub", "nam@example.com", "Nam"))
                .thenThrow(new ApiException(HttpStatus.CONFLICT, "SOCIAL_LINK_REQUIRED", "link first"));
        var contexts = new HttpSessionSecurityContextRepository();
        var handler = new SocialOAuthHandler(accounts, contexts,
                new HttpSessionCsrfTokenRepository(), "http://localhost:5173",mock(iuh.fit.soleva.core.service.AccountCartService.class));
        var user = new DefaultOAuth2User(List.of(), Map.of(
                "sub", "google-sub", "name", "Nam", "email", "nam@example.com",
                "email_verified", true), "sub");
        var token = new OAuth2AuthenticationToken(user, List.of(), "google");
        var request = new MockHttpServletRequest();
        request.getSession(true);
        var response = new MockHttpServletResponse();
        try {
            handler.onAuthenticationSuccess(request, response, token);
            assertEquals("http://localhost:5173/dang-nhap?socialError=link-required",
                    response.getRedirectedUrl());
            SecurityContext stored = (SecurityContext) request.getSession().getAttribute(
                    HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
            assertTrue(stored == null || stored.getAuthentication() == null);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
