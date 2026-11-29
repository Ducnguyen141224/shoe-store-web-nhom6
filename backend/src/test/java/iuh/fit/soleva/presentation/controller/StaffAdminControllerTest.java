package iuh.fit.soleva.presentation.controller;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import iuh.fit.soleva.core.dto.StaffDtos;
import iuh.fit.soleva.core.service.StaffAdminService;
import iuh.fit.soleva.infrastructure.security.AccountPrincipal;
import iuh.fit.soleva.presentation.exception.ApiExceptionHandler;
import org.junit.jupiter.api.*;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import java.util.LinkedHashMap;
import java.util.Map;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class StaffAdminControllerTest {
    StaffAdminService service;
    ObjectMapper json;
    MockMvc mvc;
    Map<String,Object> request;

    @BeforeEach void setup() {
        service=mock(StaffAdminService.class);
        json=Jackson2ObjectMapperBuilder.json().featuresToEnable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build();
        mvc=MockMvcBuilders.standaloneSetup(new StaffAdminController(service))
                .setControllerAdvice(new ApiExceptionHandler())
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setMessageConverters(new MappingJackson2HttpMessageConverter(json)).build();
        var admin=new AccountPrincipal(7L,"admin@example.invalid","hash","ADMIN","ACTIVE",0);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(admin,null,admin.getAuthorities()));
        request=new LinkedHashMap<>(Map.of("fullName","Nhân viên thử","email","staff@example.invalid","phone","0390000000","password","Staff@Test2026"));
    }
    @AfterEach void clearContext() { SecurityContextHolder.clearContext(); }

    @Test void acceptsCreateFieldsAndReturnsAccountWithoutPassword() throws Exception {
        when(service.create(any(),eq(7L))).thenReturn(new StaffDtos.View("41","Nhân viên thử","staff@example.invalid","0390000000","ACTIVE",0,null));
        mvc.perform(post("/api/v1/admin/staff").contentType("application/json").content(json.writeValueAsString(request)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.id").value("41"))
                .andExpect(jsonPath("$.password").doesNotExist());
        verify(service).create(new StaffDtos.Create("Nhân viên thử","staff@example.invalid","0390000000","Staff@Test2026"),7L);
    }
    @Test void extraFormStateIsRejectedByStrictCreateContract() throws Exception {
        request.put("status","ACTIVE");
        mvc.perform(post("/api/v1/admin/staff").contentType("application/json").content(json.writeValueAsString(request)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        verifyNoInteractions(service);
    }
    @Test void invalidFieldsReturnSpecificVietnameseMessages() throws Exception {
        request.put("phone","123");request.put("password","short");
        mvc.perform(post("/api/v1/admin/staff").contentType("application/json").content(json.writeValueAsString(request)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors.phone").value("Số điện thoại gồm 10 chữ số bắt đầu bằng 0, hoặc +84 và 9 chữ số."))
                .andExpect(jsonPath("$.fieldErrors.password").value("Mật khẩu phải có từ 8 đến 128 ký tự."));
        verifyNoInteractions(service);
    }
}
