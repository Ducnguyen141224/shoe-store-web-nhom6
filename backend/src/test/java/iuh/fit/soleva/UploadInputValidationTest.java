package iuh.fit.soleva;

import iuh.fit.soleva.core.dto.ProductImageDtos.ImageResult;
import iuh.fit.soleva.core.service.ProductImageService;
import iuh.fit.soleva.presentation.controller.AdminProductImageController;
import iuh.fit.soleva.presentation.exception.ApiExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import java.util.List;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class UploadInputValidationTest {
    ProductImageService service;
    MockMvc mvc;
    @BeforeEach void setup() {
        service = mock(ProductImageService.class);
        mvc = MockMvcBuilders.standaloneSetup(new AdminProductImageController(service))
                .setControllerAdvice(new ApiExceptionHandler()).build();
    }
    MockMultipartFile file() { return new MockMultipartFile("file", "shoe.png", "image/png", CatalogImageTestSupport.pixels("png")); }

    @Test void invalidProductVersionIdentifiesParameterBeforeCallingService() throws Exception {
        mvc.perform(multipart("/api/v1/admin/products/2/images").file(file()).param("productVersion", "undefined"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.parameter").value("productVersion"))
                .andExpect(jsonPath("$.detail").value("Tham số 'productVersion' phải là số nguyên."));
        verifyNoInteractions(service);
    }
    @Test void unresolvedColorVariableIdentifiesParameterBeforeCallingService() throws Exception {
        mvc.perform(multipart("/api/v1/admin/products/2/images").file(file()).param("productVersion", "1").param("colorId", "{{whiteId}}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.parameter").value("colorId"));
        verifyNoInteractions(service);
    }
    @Test void missingFileIdentifiesMultipartFieldBeforeCallingService() throws Exception {
        mvc.perform(multipart("/api/v1/admin/products/2/images").param("productVersion", "1").param("colorId", "1"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.part").value("file"));
        verifyNoInteractions(service);
    }
    @Test void missingVersionIdentifiesParameterBeforeCallingService() throws Exception {
        mvc.perform(multipart("/api/v1/admin/products/2/images").file(file()))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.parameter").value("productVersion"));
        verifyNoInteractions(service);
    }
    @Test void validMultipartBindsFileVersionAndOptionalColor() throws Exception {
        when(service.upload(eq(2L), eq(1L), eq(1L), eq("Giày test"), any()))
                .thenReturn(new ImageResult(2L, 2L, List.of()));
        mvc.perform(multipart("/api/v1/admin/products/2/images").file(file()).param("productVersion", "1")
                        .param("colorId", "1").param("altText", "Giày test"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.productVersion").value(2));
        verify(service).upload(eq(2L), eq(1L), eq(1L), eq("Giày test"), any());
    }
}
