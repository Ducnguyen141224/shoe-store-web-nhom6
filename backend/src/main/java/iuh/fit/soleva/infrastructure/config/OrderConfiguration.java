package iuh.fit.soleva.infrastructure.config;
import org.springframework.context.annotation.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Configuration
public class OrderConfiguration {
    @Bean
    org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer moneyAsString() {
        return builder -> builder.serializerByType(java.math.BigDecimal.class,
                com.fasterxml.jackson.databind.ser.std.ToStringSerializer.instance)
            .featuresToEnable(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .featuresToDisable(com.fasterxml.jackson.databind.DeserializationFeature.ACCEPT_FLOAT_AS_INT);
    }
    @Bean
    TransactionTemplate orderTransactionTemplate(PlatformTransactionManager manager) {
        return new TransactionTemplate(manager);
    }
}
