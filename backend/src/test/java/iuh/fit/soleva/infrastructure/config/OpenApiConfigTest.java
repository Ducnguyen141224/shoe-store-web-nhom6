package iuh.fit.soleva.infrastructure.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.HandlerMethod;

import static org.assertj.core.api.Assertions.assertThat;

class OpenApiConfigTest {

    private final OpenApiConfig config = new OpenApiConfig();

    @Test
    void catalogOpenApiRegistersInfoAndSecuritySchemes() {
        OpenAPI api = config.catalogOpenApi();
        assertThat(api.getInfo()).isNotNull();
        assertThat(api.getInfo().getTitle()).isEqualTo("SOLEVA E-Commerce REST API");
        assertThat(api.getInfo().getVersion()).isEqualTo("1.0.0");
        assertThat(api.getComponents().getSecuritySchemes())
                .containsKeys("basicAuth", "cookieAuth", "shippingWebhookKey");
    }

    @Test
    void customizerAddsCsrfToApiMutationsAndShippingKeyOnlyToShippingWebhook() throws NoSuchMethodException {
        var customizer = config.adminApiDocumentation();

        Operation adminPost = customizer.customize(new Operation(),
                new HandlerMethod(new DummyAdminController(), DummyAdminController.class.getMethod("create")));
        assertThat(adminPost.getSecurity().toString()).contains("basicAuth").contains("cookieAuth");
        assertThat(adminPost.getParameters()).extracting("name").contains("X-CSRF-TOKEN");

        Operation customerPost = customizer.customize(new Operation(),
                new HandlerMethod(new DummyCustomerController(), DummyCustomerController.class.getMethod("submit")));
        assertThat(customerPost.getParameters()).extracting("name").contains("X-CSRF-TOKEN");

        Operation customerGet = customizer.customize(new Operation(),
                new HandlerMethod(new DummyCustomerController(), DummyCustomerController.class.getMethod("read")));
        assertThat(customerGet.getParameters()).isNull();

        Operation webhookPost = customizer.customize(new Operation(),
                new HandlerMethod(new DummyWebhookController(), DummyWebhookController.class.getMethod("shipping")));
        assertThat(webhookPost.getSecurity().toString()).contains("shippingWebhookKey");
        assertThat(webhookPost.getParameters()).isNull();
    }

    @RestController
    @RequestMapping("/api/v1/admin/sample")
    static class DummyAdminController {
        @PostMapping
        public void create() {
        }
    }

    @RestController
    @RequestMapping("/api/v1/me/sample")
    static class DummyCustomerController {
        @PostMapping
        public void submit() {
        }

        @GetMapping
        public void read() {
        }
    }

    @RestController
    @RequestMapping("/api/v1/webhooks")
    static class DummyWebhookController {
        @PostMapping("/shipping")
        public void shipping() {
        }
    }
}
