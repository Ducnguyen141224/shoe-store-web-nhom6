package iuh.fit.soleva.infrastructure;

import iuh.fit.soleva.core.service.AssistantCatalogSyncService;
import iuh.fit.soleva.infrastructure.config.AssistantCatalogSyncConfig;
import org.junit.jupiter.api.Test;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.scheduling.TaskScheduler;
import java.util.concurrent.atomic.AtomicReference;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class AssistantCatalogWorkerConfigTest {
    private final AssistantCatalogSyncService sync=mock(AssistantCatalogSyncService.class);
    private final ApplicationContextRunner runner=new ApplicationContextRunner()
            .withUserConfiguration(AssistantCatalogSyncConfig.class)
            .withBean(AssistantCatalogSyncService.class,() -> sync);

    @Test void workerUsesItsOwnThreadWithoutReplacingTheDefaultMailAndOrderScheduler() {
        var thread=new AtomicReference<String>();
        doAnswer(call -> { thread.set(Thread.currentThread().getName()); return null; }).when(sync).poll();
        runner.withPropertyValues("app.ai.rag.enabled=true","app.ai.catalog-sync.poll-ms=1000").run(context -> {
            assertThat(context).hasSingleBean(AssistantCatalogSyncConfig.CatalogWorker.class);
            assertThat(context.getBeansOfType(TaskScheduler.class)).isEmpty();
            context.getBean(ApplicationRunner.class).run(null);
            verify(sync,timeout(5000)).poll();
            assertThat(thread.get()).startsWith("assistant-catalog-");
        });
    }

    @Test void disabledRagOrExplicitPauseCreatesNoWorker() {
        runner.withPropertyValues("app.ai.rag.enabled=false").run(context ->
                assertThat(context).doesNotHaveBean(AssistantCatalogSyncConfig.CatalogWorker.class));
        runner.withPropertyValues("app.ai.rag.enabled=true","app.ai.catalog-sync.enabled=false").run(context ->
                assertThat(context).doesNotHaveBean(AssistantCatalogSyncConfig.CatalogWorker.class));
        verifyNoInteractions(sync);
    }
}
