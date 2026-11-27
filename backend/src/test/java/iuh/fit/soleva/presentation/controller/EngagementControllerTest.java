package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.dto.StoreDtos.ContactResponse;
import iuh.fit.soleva.core.service.EngagementService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import java.time.Instant;
import java.util.List;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class EngagementControllerTest {
    private final EngagementService service = mock(EngagementService.class);
    private MockMvc mvc;
    private final ContactResponse contact = new ContactResponse("1","Khách thử","test@example.com",
            "Hỏi sản phẩm","Cần tư vấn size","NEW",Instant.parse("2026-11-27T00:00:00Z"));

    @BeforeEach void setup() {
        mvc = MockMvcBuilders.standaloneSetup(new EngagementController(service)).build();
    }

    @Test void removedNewsletterRoutesCannotRegisterOrConfirmSubscribers() throws Exception {
        for (String action : List.of("subscriptions","confirm","unsubscribe")) {
            mvc.perform(post("/api/v1/newsletter/"+action).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"email\":\"test@example.com\",\"consent\":true,\"token\":\"old-token\"}"))
                    .andExpect(status().isNotFound());
        }
        for (String action : List.of("confirm","unsubscribe")) {
            mvc.perform(get("/api/v1/newsletter/"+action).param("token","old-token")).andExpect(status().isNotFound());
            mvc.perform(post("/api/v1/newsletter/"+action).contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .param("token","old-token")).andExpect(status().isNotFound());
        }
        verifyNoInteractions(service);
    }

    @Test void contactFormStillAcceptsValidRequests() throws Exception {
        when(service.contact(any())).thenReturn(contact);
        mvc.perform(post("/api/v1/contact-messages").contentType(MediaType.APPLICATION_JSON)
                .content("{\"fullName\":\"Khách thử\",\"email\":\"test@example.com\",\"subject\":\"Hỏi sản phẩm\",\"message\":\"Cần tư vấn size\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value("1"));
        verify(service).contact(argThat(request -> request.email().equals("test@example.com")));
    }

    @Test void invalidContactStillFailsValidation() throws Exception {
        mvc.perform(post("/api/v1/contact-messages").contentType(MediaType.APPLICATION_JSON)
                .content("{\"fullName\":\"\",\"email\":\"wrong\",\"subject\":\"\",\"message\":\"\"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test void adminContactListAndStatusUpdateRemainAvailable() throws Exception {
        when(service.contacts(0)).thenReturn(List.of(contact));
        when(service.updateContact(1,"RESOLVED")).thenReturn(contact);
        mvc.perform(get("/api/v1/admin/contact-messages")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("1"));
        mvc.perform(patch("/api/v1/admin/contact-messages/1").contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"RESOLVED\"}")).andExpect(status().isOk());
        verify(service).updateContact(1,"RESOLVED");
    }
}
