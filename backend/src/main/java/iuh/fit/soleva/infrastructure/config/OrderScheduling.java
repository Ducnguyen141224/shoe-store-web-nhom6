package iuh.fit.soleva.infrastructure.config;
import org.springframework.context.annotation.Configuration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
@ConditionalOnProperty(name="soleva.orders.scheduling", havingValue="true", matchIfMissing=true)
public class OrderScheduling {}
