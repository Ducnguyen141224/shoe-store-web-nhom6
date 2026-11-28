package iuh.fit.soleva.infrastructure.config;

import iuh.fit.soleva.core.service.AssistantHistoryService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.*;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import java.time.*;

@Configuration
@ConditionalOnProperty(name="app.ai.history.enabled",havingValue="true",matchIfMissing=true)
public class AssistantHistoryConfig {
    @Bean
    HistoryWorker assistantHistoryWorker(AssistantHistoryService service,@Value("${app.ai.history.poll-ms:3000}") long delay) {
        return new HistoryWorker(service,delay);
    }
    @Bean ApplicationRunner startAssistantHistory(HistoryWorker worker) { return args -> worker.start(); }
    public static class HistoryWorker implements AutoCloseable {
        private final ThreadPoolTaskScheduler scheduler=new ThreadPoolTaskScheduler();
        private final AssistantHistoryService service;
        private final long delay;
        HistoryWorker(AssistantHistoryService service,long delay) { this.service=service; this.delay=delay; }
        void start() {
            scheduler.setPoolSize(1); scheduler.setThreadNamePrefix("assistant-history-");scheduler.setDaemon(true);scheduler.initialize();
            scheduler.scheduleWithFixedDelay(() -> { try {service.poll();} catch (RuntimeException error) {
                org.slf4j.LoggerFactory.getLogger(HistoryWorker.class).warn("Chat history queue unavailable ({})",error.getClass().getSimpleName());
            } },Instant.now().plusSeconds(3),Duration.ofMillis(Math.max(1000,delay)));
        }
        @Override public void close() { scheduler.shutdown(); }
    }
}
