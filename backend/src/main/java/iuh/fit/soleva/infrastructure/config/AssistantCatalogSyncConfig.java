package iuh.fit.soleva.infrastructure.config;

import iuh.fit.soleva.core.service.AssistantCatalogSyncService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import java.time.Duration;
import java.time.Instant;

@Configuration
@ConditionalOnProperty(name="app.ai.rag.enabled",havingValue="true")
public class AssistantCatalogSyncConfig {
    @Bean
    @ConditionalOnProperty(name="app.ai.catalog-sync.enabled",havingValue="true",matchIfMissing=true)
    public CatalogWorker assistantCatalogWorker(AssistantCatalogSyncService sync,
            @Value("${app.ai.catalog-sync.poll-ms:5000}") long delay) {
        return new CatalogWorker(sync,delay);
    }

    @Bean
    @ConditionalOnProperty(name="app.ai.catalog-sync.enabled",havingValue="true",matchIfMissing=true)
    public ApplicationRunner startAssistantCatalogSync(CatalogWorker worker) {
        return args -> worker.start();
    }

    /** A wrapper keeps this scheduler out of Spring's default scheduler lookup for mail/orders. */
    public static final class CatalogWorker implements AutoCloseable {
        private final ThreadPoolTaskScheduler scheduler=new ThreadPoolTaskScheduler();
        private final AssistantCatalogSyncService sync;
        private final long delay;
        CatalogWorker(AssistantCatalogSyncService sync,long delay) { this.sync=sync; this.delay=delay; }
        void start() {
            scheduler.setPoolSize(1);
            scheduler.setThreadNamePrefix("assistant-catalog-");
            scheduler.setDaemon(true);
            scheduler.setAwaitTerminationSeconds(3);
            scheduler.initialize();
            scheduler.scheduleWithFixedDelay(sync::poll,Instant.now().plusSeconds(3),Duration.ofMillis(Math.max(1000,delay)));
        }
        @Override public void close() { scheduler.shutdown(); }
    }
}
