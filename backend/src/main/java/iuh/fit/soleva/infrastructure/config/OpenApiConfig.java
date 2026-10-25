package iuh.fit.soleva.infrastructure.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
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
        return new OpenAPI().components(new Components().addSecuritySchemes("basicAuth",
                new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("basic")));
    }

    @Bean
    OperationCustomizer adminApiDocumentation() {
        return (operation, handler) -> {
            var controller = AnnotatedElementUtils.findMergedAnnotation(handler.getBeanType(), RequestMapping.class);
            var method = AnnotatedElementUtils.findMergedAnnotation(handler.getMethod(), RequestMapping.class);
            boolean mutation = method != null && Arrays.stream(method.method()).anyMatch(this::changesData);
            if (controller == null || Arrays.stream(controller.value()).noneMatch(path -> path.startsWith("/api/v1/admin")
                    || (path.endsWith("/reviews") && mutation))) {
                return operation;
            }
            operation.addSecurityItem(new SecurityRequirement().addList("basicAuth"));
            if (mutation) {
                operation.addParametersItem(new Parameter().name("X-CSRF-TOKEN").in("header")
                        .required(true).schema(new StringSchema())
                        .description("Lấy token từ GET /api/v1/auth/csrf trong cùng trình duyệt/Session."));
            }
            return operation;
        };
    }

    private boolean changesData(RequestMethod method) {
        return method != RequestMethod.GET && method != RequestMethod.HEAD && method != RequestMethod.OPTIONS;
    }
}
