package iuh.fit.soleva.infrastructure.config;

import org.springframework.ai.document.MetadataMode;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.openai.OpenAiEmbeddingModel;
import org.springframework.ai.openai.OpenAiEmbeddingOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.ai.vectorstore.mariadb.MariaDBVectorStore;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

/** Embeddings call Google's API directly; chat keeps its independent 9Router configuration. */
@Configuration
@ConditionalOnProperty(name = "app.ai.rag.enabled", havingValue = "true")
public class AssistantRagConfig {
    @Bean
    public EmbeddingModel catalogEmbeddingModel(
            RestClient.Builder restClientBuilder,
            @Value("${app.ai.embedding.base-url}") String baseUrl,
            @Value("${app.ai.embedding.path}") String embeddingsPath,
            @Value("${app.ai.embedding.api-key}") String apiKey,
            @Value("${app.ai.embedding.model}") String model,
            @Value("${app.ai.vector.dimensions}") int dimensions) {
        org.springframework.util.Assert.hasText(apiKey,
                "Cần đặt GEMINI_API_KEY trước khi bật AI_RAG_ENABLED.");
        org.springframework.util.Assert.isTrue(dimensions >= 128 && dimensions <= 3072,
                "Số chiều Gemini embedding phải nằm trong khoảng 128 đến 3072.");
        var api = OpenAiApi.builder().baseUrl(baseUrl).apiKey(apiKey)
                .embeddingsPath(embeddingsPath)
                .restClientBuilder(restClientBuilder.clone()).build();
        return new OpenAiEmbeddingModel(api, MetadataMode.NONE,
                OpenAiEmbeddingOptions.builder().model(model).dimensions(dimensions).build());
    }

    @Bean
    public MariaDBVectorStore catalogVectorStore(
            JdbcTemplate jdbcTemplate,
            @Qualifier("catalogEmbeddingModel") EmbeddingModel embeddingModel,
            @Value("${app.ai.vector.table}") String table,
            @Value("${app.ai.vector.dimensions}") int dimensions) {
        org.springframework.util.Assert.isTrue(table.length() <= 50 && table.matches("soleva_vectors_[a-z0-9_]+"),
                "Tên bảng vector phải bắt đầu bằng soleva_vectors_, tối đa 50 ký tự, chỉ gồm chữ thường, số và gạch dưới.");
        return MariaDBVectorStore.builder(jdbcTemplate, embeddingModel)
                .vectorTableName(table).dimensions(dimensions)
                .initializeSchema(true).removeExistingVectorStoreTable(false).build();
    }
}
