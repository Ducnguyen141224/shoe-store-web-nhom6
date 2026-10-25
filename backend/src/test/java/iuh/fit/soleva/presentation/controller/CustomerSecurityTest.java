package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.dto.AuthDtos.PageResponse;
import iuh.fit.soleva.core.service.CustomerAdminService;
import iuh.fit.soleva.core.repository.UserRepository;
import iuh.fit.soleva.infrastructure.security.AccountSessionFilter;
import iuh.fit.soleva.infrastructure.security.SecurityConfig;
import iuh.fit.soleva.infrastructure.security.SecurityErrorWriter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(CustomerAdminController.class)
@Import({SecurityConfig.class, AccountSessionFilter.class, SecurityErrorWriter.class})
class CustomerSecurityTest {
    @Autowired MockMvc mvc;
    @MockitoBean CustomerAdminService customers;
    @MockitoBean UserRepository users;
    @MockitoBean UserDetailsService userDetails;

    @Test
    void guestAndCustomerCannotReadAdminCustomers() throws Exception {
        mvc.perform(get("/api/v1/admin/customers")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/admin/customers").with(user("customer").roles("CUSTOMER")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(customers);
    }

    @Test
    void adminCanReadButCannotMutateWithoutCsrf() throws Exception {
        when(customers.list(isNull(), isNull(), eq(0), eq(20)))
                .thenReturn(new PageResponse<>(List.of(), 0, 20, 0, 0));
        mvc.perform(get("/api/v1/admin/customers").with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk());
        mvc.perform(delete("/api/v1/admin/customers/7").with(user("admin").roles("ADMIN")))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/v1/admin/customers/7").with(user("admin").roles("ADMIN")).with(csrf()))
                .andExpect(status().isNoContent());
        verify(customers).delete(7L);
    }
}
