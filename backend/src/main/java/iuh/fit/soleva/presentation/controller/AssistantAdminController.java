package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.service.AssistantRetrievalService;
import iuh.fit.soleva.core.service.InteractionService;
import iuh.fit.soleva.core.service.AssistantCatalogSyncService;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
import org.springframework.context.ApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.ai.vectorstore.VectorStore;

@RestController
@RequestMapping("/api/v1/admin/assistant")
public class AssistantAdminController {
    private final AssistantRetrievalService retrieval;
    private final InteractionService interactions;
    private final Environment environment;
    private final ApplicationContext context;
    private final AssistantCatalogSyncService sync;
    public AssistantAdminController(AssistantRetrievalService retrieval, InteractionService interactions,
                                    Environment environment, ApplicationContext context, AssistantCatalogSyncService sync) {
        this.retrieval = retrieval;
        this.interactions = interactions;
        this.environment = environment;
        this.context = context;
        this.sync=sync;
    }
    @GetMapping("/status")
    public Map<String, Object> status() {
        return Map.of("activeProfiles", environment.getActiveProfiles(),
                "ragEnabled", environment.getProperty("app.ai.rag.enabled", Boolean.class, false),
                "localConfigPresent", new ClassPathResource("application-local.properties").exists(),
                "vectorStorePresent", context.getBeanNamesForType(VectorStore.class).length > 0,
                "catalogSync",sync.status());
    }
    @PostMapping("/index")
    public Map<String, Object> index() { return retrieval.reindex(); }

    @GetMapping("/tracking")
    public Map<String, Object> tracking(@RequestParam(defaultValue = "30") int days) {
        return interactions.summary(days);
    }
}
