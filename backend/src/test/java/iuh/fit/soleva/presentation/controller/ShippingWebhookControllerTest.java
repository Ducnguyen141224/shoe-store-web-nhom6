package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.dto.ShippingWebhookDtos.Result;
import iuh.fit.soleva.core.repository.UserRepository;
import iuh.fit.soleva.core.service.OrderWorkflowService;
import iuh.fit.soleva.core.service.ShippingWebhookService;
import iuh.fit.soleva.infrastructure.security.AccountSessionFilter;
import iuh.fit.soleva.infrastructure.security.SecurityConfig;
import iuh.fit.soleva.infrastructure.security.SecurityErrorWriter;
import iuh.fit.soleva.presentation.exception.ApiExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({ShippingWebhookController.class, AdminOrderController.class})
@Import({SecurityConfig.class, AccountSessionFilter.class, SecurityErrorWriter.class, ApiExceptionHandler.class})
@TestPropertySource(properties = "soleva.shipping.webhook-api-key=test-shipper-key")
class ShippingWebhookControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean ShippingWebhookService shippingWebhook;
    @MockitoBean OrderWorkflowService orderWorkflow;
    @MockitoBean UserRepository users;
    @MockitoBean UserDetailsService userDetails;

    @Test
    void shippingWebhookRejectsMissingOrInvalidApiKey() throws Exception {
        String body = "{\"trackingCode\":\"GHN12345678\",\"event\":\"PICKED_UP\"}";
        mvc.perform(post("/api/v1/webhooks/shipping").contentType("application/json").content(body))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        mvc.perform(post("/api/v1/webhooks/shipping")
                        .header("Authorization", "Apikey wrong-key")
                        .contentType("application/json").content(body))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        verifyNoInteractions(shippingWebhook);
    }

    @Test
    void shippingWebhookAcceptsApikeyOrCustomHeaderWithoutCsrfAndValidatesBody() throws Exception {
        Result expected = new Result(true, false, "PICKED_UP", "SLV123", "GHN12345678",
                "SHIPPING", "UNPAID", "Đã xác nhận lấy hàng");
        when(shippingWebhook.process(any())).thenReturn(expected);

        mvc.perform(post("/api/v1/webhooks/shipping")
                        .header("Authorization", "Apikey test-shipper-key")
                        .contentType("application/json")
                        .content("{\"trackingCode\":\"GHN12345678\",\"event\":\"PICKED_UP\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.orderStatus").value("SHIPPING"));

        mvc.perform(post("/api/v1/webhooks/shipping")
                        .header("X-Shipping-Key", "test-shipper-key")
                        .contentType("application/json")
                        .content("{\"trackingCode\":\"GHN12345678\",\"event\":\"PICKED_UP\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trackingCode").value("GHN12345678"));

        mvc.perform(post("/api/v1/webhooks/shipping")
                        .header("X-Shipping-Key", "test-shipper-key")
                        .contentType("application/json")
                        .content("{\"trackingCode\":\"\",\"event\":\"PICKED_UP\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void createShipmentRequiresAdminRole() throws Exception {
        mvc.perform(post("/api/v1/admin/orders/55/shipment")
                        .with(user("c").roles("CUSTOMER")).with(csrf())
                        .contentType("application/json")
                        .content("{\"shippingCarrier\":\"GHN\",\"version\":1}"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(orderWorkflow);
    }
}
