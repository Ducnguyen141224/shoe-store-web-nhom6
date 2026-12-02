package iuh.fit.soleva.infrastructure.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;

import java.util.Arrays;

@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI catalogOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("SOLEVA E-Commerce REST API")
                        .version("1.0.0")
                        .description("""
                                Đặc tả REST API hệ thống bán giày dép SOLEVA (Spring Boot 3.5 + Spring Security Session/CSRF).
                                - Xác thực người dùng qua Session Cookie (`JSESSIONID`) tại `POST /api/v1/auth/login`.
                                - Mọi thao tác ghi dữ liệu (`POST`, `PUT`, `PATCH`, `DELETE`, trừ `/api/v1/webhooks/**`) yêu cầu header `X-CSRF-TOKEN` lấy từ `GET /api/v1/auth/csrf`.
                                - Webhook giả lập ĐVVC (`/api/v1/webhooks/shipping`) dùng header `X-Shipping-Key`.
                                """))
                .components(new Components()
                        .addSecuritySchemes("basicAuth",
                                new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("basic"))
                        .addSecuritySchemes("cookieAuth",
                                new SecurityScheme().type(SecurityScheme.Type.APIKEY)
                                        .in(SecurityScheme.In.COOKIE).name("JSESSIONID"))
                        .addSecuritySchemes("shippingWebhookKey",
                                new SecurityScheme().type(SecurityScheme.Type.APIKEY)
                                        .in(SecurityScheme.In.HEADER).name("X-Shipping-Key")));
    }

    @Bean
    OperationCustomizer adminApiDocumentation() {
        return (operation, handler) -> {
            var controller = AnnotatedElementUtils.findMergedAnnotation(handler.getBeanType(), RequestMapping.class);
            var method = AnnotatedElementUtils.findMergedAnnotation(handler.getMethod(), RequestMapping.class);
            boolean mutation = method != null && Arrays.stream(method.method()).anyMatch(this::changesData);
            if (controller == null) {
                return operation;
            }

            String[] controllerPaths = controller.value();
            boolean isShippingWebhook = Arrays.stream(controllerPaths).anyMatch(path -> path.startsWith("/api/v1/webhooks/shipping"))
                    || (method != null && Arrays.stream(controllerPaths).anyMatch(path -> path.equals("/api/v1/webhooks"))
                    && Arrays.stream(method.value()).anyMatch(mPath -> mPath.startsWith("/shipping")));
            if (isShippingWebhook) {
                operation.addSecurityItem(new SecurityRequirement().addList("shippingWebhookKey"));
                return operation;
            }
            boolean isWebhook = Arrays.stream(controllerPaths).anyMatch(path -> path.startsWith("/api/v1/webhooks"));
            if (isWebhook) {
                return operation;
            }

            boolean isAdminOrReview = Arrays.stream(controllerPaths)
                    .anyMatch(path -> path.startsWith("/api/v1/admin") || (path.endsWith("/reviews") && mutation));
            if (isAdminOrReview) {
                operation.addSecurityItem(new SecurityRequirement().addList("basicAuth"));
                operation.addSecurityItem(new SecurityRequirement().addList("cookieAuth"));
            }

            boolean isApiEndpoint = Arrays.stream(controllerPaths).anyMatch(path -> path.startsWith("/api/v1"));
            if (isApiEndpoint && mutation) {
                boolean hasCsrfParam = operation.getParameters() != null
                        && operation.getParameters().stream().anyMatch(p -> "X-CSRF-TOKEN".equalsIgnoreCase(p.getName()));
                if (!hasCsrfParam) {
                    operation.addParametersItem(new Parameter().name("X-CSRF-TOKEN").in("header")
                            .required(true).schema(new StringSchema())
                            .description("Lấy token từ GET /api/v1/auth/csrf trong cùng trình duyệt/Session."));
                }
            }
            return operation;
        };
    }

    private boolean changesData(RequestMethod method) {
        return method != RequestMethod.GET && method != RequestMethod.HEAD && method != RequestMethod.OPTIONS;
    }
}
