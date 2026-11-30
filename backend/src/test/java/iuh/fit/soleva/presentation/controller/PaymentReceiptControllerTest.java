package iuh.fit.soleva.presentation.controller;

import com.fasterxml.jackson.databind.DeserializationFeature;
import iuh.fit.soleva.core.dto.ConfirmPaymentRequest;
import iuh.fit.soleva.core.dto.PaymentResponse;
import iuh.fit.soleva.core.entity.PaymentStatus;
import iuh.fit.soleva.core.service.PaymentService;
import iuh.fit.soleva.infrastructure.security.AccountPrincipal;
import iuh.fit.soleva.presentation.exception.ApiExceptionHandler;
import org.junit.jupiter.api.*;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class PaymentReceiptControllerTest {
    PaymentService service;
    MockMvc mvc;

    @BeforeEach void setup() {
        service=mock(PaymentService.class);
        mvc=MockMvcBuilders.standaloneSetup(new PaymentController(service))
                .setControllerAdvice(new ApiExceptionHandler())
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setMessageConverters(new MappingJackson2HttpMessageConverter(Jackson2ObjectMapperBuilder.json()
                        .featuresToEnable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build())).build();
        var admin=new AccountPrincipal(7L,"admin@example.invalid","hash","ADMIN","ACTIVE",0);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(admin,null,admin.getAuthorities()));
    }
    @AfterEach void clearContext() { SecurityContextHolder.clearContext(); }

    @Test void confirmsWithoutAmountOrReceiptAndTakesActorFromSession() throws Exception {
        when(service.confirmPayment(eq(10L),any())).thenReturn(PaymentResponse.builder().id(10L).status(PaymentStatus.PAID).build());
        mvc.perform(post("/api/v1/payments/10/confirm").contentType(MediaType.APPLICATION_JSON)
                .content("{\"version\":3,\"expectedReference\":\"ORDER-R0\",\"confirmedBy\":99}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PAID"));
        var request=ArgumentCaptor.forClass(ConfirmPaymentRequest.class);
        verify(service).confirmPayment(eq(10L),request.capture());
        assertThat(request.getValue().getAmount()).isNull();
        assertThat(request.getValue().getReference()).isNull();
        assertThat(request.getValue().getConfirmedBy()).isEqualTo(7L);
        assertThat(request.getValue().getVersion()).isEqualTo(3L);
    }
    @Test void recordsLateReceiptWithoutAmountOrExternalReceipt() throws Exception {
        when(service.recordLateReceipt(eq(10L),any())).thenReturn(PaymentResponse.builder().id(10L).status(PaymentStatus.REFUND_PENDING).build());
        mvc.perform(post("/api/v1/payments/10/late-receipt").contentType(MediaType.APPLICATION_JSON)
                .content("{\"version\":3,\"expectedReference\":\"ORDER-R0\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("REFUND_PENDING"));
        var request=ArgumentCaptor.forClass(ConfirmPaymentRequest.class);
        verify(service).recordLateReceipt(eq(10L),request.capture());
        assertThat(request.getValue().getConfirmedBy()).isEqualTo(7L);
    }
    @Test void stillRequiresCurrentVersionAndPaymentReference() throws Exception {
        mvc.perform(post("/api/v1/payments/10/confirm").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        verifyNoInteractions(service);
    }
}
