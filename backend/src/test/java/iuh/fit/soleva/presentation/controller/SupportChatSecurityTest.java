package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.dto.SupportChatDtos.*;
import iuh.fit.soleva.core.entity.SupportConversation.SenderRole;
import iuh.fit.soleva.core.entity.UserAccount;
import iuh.fit.soleva.core.repository.UserRepository;
import iuh.fit.soleva.core.service.SupportChatService;
import iuh.fit.soleva.core.service.SupportChatSseHub;
import iuh.fit.soleva.infrastructure.security.AccountPrincipal;
import iuh.fit.soleva.infrastructure.security.AccountSessionFilter;
import iuh.fit.soleva.infrastructure.security.SecurityConfig;
import iuh.fit.soleva.infrastructure.security.SecurityErrorWriter;
import iuh.fit.soleva.presentation.exception.ApiExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(SupportChatController.class)
@Import({SecurityConfig.class, AccountSessionFilter.class, SecurityErrorWriter.class, ApiExceptionHandler.class})
class SupportChatSecurityTest {

    @Autowired MockMvc mvc;
    @MockitoBean SupportChatService service;
    @MockitoBean SupportChatSseHub sseHub;
    @MockitoBean UserRepository users;
    @MockitoBean UserDetailsService userDetails;

    private UserAccount activeAccount() {
        UserAccount account = new UserAccount();
        account.setStatus("ACTIVE");
        account.setSecurityVersion(0);
        return account;
    }

    @Test
    void guestsAndWrongRolesAreBlocked() throws Exception {
        mvc.perform(get("/api/v1/me/support-chat")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/admin/support-chat/conversations")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/admin/support-chat/conversations").with(user("c").roles("CUSTOMER")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/me/support-chat").with(user("a").roles("ADMIN")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/me/support-chat/messages")
                        .with(user("c").roles("CUSTOMER"))
                        .contentType("application/json")
                        .content("{\"content\":\"Xin chào\"}"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(service, sseHub);
    }

    @Test
    void customerCanSendMessageAndMarkReadWithCsrf() throws Exception {
        var customerPrincipal = new AccountPrincipal(10L, "c@soleva.vn", "unused", "CUSTOMER", "ACTIVE", 0);
        when(users.findById(10L)).thenReturn(Optional.of(activeAccount()));
        when(service.sendCustomerMessage(eq(10L), any())).thenReturn(new MessageView(
                1L, 100L, 10L, "Nam", SenderRole.CUSTOMER, "Xin chào shop", null, Instant.now(), null));
        when(service.markCustomerRead(10L)).thenReturn(null);

        mvc.perform(post("/api/v1/me/support-chat/messages")
                        .with(user(customerPrincipal))
                        .with(csrf())
                        .contentType("application/json")
                        .content("{\"content\":\"Xin chào shop\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.content").value("Xin chào shop"));

        mvc.perform(post("/api/v1/me/support-chat/read")
                        .with(user(customerPrincipal))
                        .with(csrf()))
                .andExpect(status().isNoContent());
    }

    @Test
    void adminCanListConversationsReplyAndOpenSseStream() throws Exception {
        var adminPrincipal = new AccountPrincipal(1L, "admin@soleva.vn", "unused", "ADMIN", "ACTIVE", 0);
        when(users.findById(1L)).thenReturn(Optional.of(activeAccount()));
        when(service.listAdminConversations("", false)).thenReturn(List.of());
        when(service.sendAdminMessage(eq(1L), eq(100L), any())).thenReturn(new MessageView(
                2L, 100L, 1L, "Admin", SenderRole.ADMIN, "Shop chào bạn", null, Instant.now(), null));
        when(sseHub.subscribeAdmin()).thenReturn(new SseEmitter());

        mvc.perform(get("/api/v1/admin/support-chat/conversations").with(user(adminPrincipal)))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));

        mvc.perform(post("/api/v1/admin/support-chat/conversations/100/messages")
                        .with(user(adminPrincipal))
                        .with(csrf())
                        .contentType("application/json")
                        .content("{\"content\":\"Shop chào bạn\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.senderRole").value("ADMIN"));

        mvc.perform(get("/api/v1/admin/support-chat/stream").with(user(adminPrincipal)))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Accel-Buffering", "no"));
    }
}
