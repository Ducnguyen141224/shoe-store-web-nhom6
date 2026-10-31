package iuh.fit.soleva.infrastructure;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.mariadb.MariaDBVectorStore;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.support.ResourcePropertySource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Real MariaDB SQL, controlled vectors, no Gemini quota or business-table writes. */
@EnabledIfEnvironmentVariable(named = "MARIADB_VECTOR_LIVE_TEST", matches = "true")
class AssistantVectorLiveTest {
    @Test void persistsUpsertsAndSearchesNativeMariaDbVectors() throws Exception {
        var environment = new StandardEnvironment();
        environment.getPropertySources().addLast(new ResourcePropertySource("classpath:application.properties"));
        var datasource = new DriverManagerDataSource(environment.getRequiredProperty("spring.datasource.url"),
                environment.getRequiredProperty("spring.datasource.username"),
                environment.getRequiredProperty("spring.datasource.password"));
        var jdbc = new JdbcTemplate(datasource);
        assertThat(jdbc.queryForObject("SELECT VERSION()", String.class)).contains("MariaDB");
        var embedding = mock(EmbeddingModel.class);
        when(embedding.dimensions()).thenReturn(3);
        when(embedding.embed(anyString())).thenReturn(new float[]{1, 0, 0});
        when(embedding.embed(anyList(), any(), any())).thenReturn(List.of(new float[]{1, 0, 0}, new float[]{0, 1, 0}));
        String table = "soleva_vectors_test_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        var store = MariaDBVectorStore.builder(jdbc, embedding).vectorTableName(table).dimensions(3)
                .initializeSchema(true).removeExistingVectorStoreTable(false).build();
        try {
            store.afterPropertiesSet();
            String id = UUID.randomUUID().toString();
            var documents = List.of(new Document(id, "School sneaker", Map.of("productId", 101)),
                    new Document(UUID.randomUUID().toString(), "Work boot", Map.of("productId", 102)));
            store.add(documents);
            store.add(documents);
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class)).isEqualTo(2);
            var result = store.similaritySearch(SearchRequest.builder().query("School sneaker")
                    .topK(1).similarityThreshold(0.5).build());
            assertThat(result).hasSize(1);
            assertThat(result.getFirst().getMetadata().get("productId").toString()).isEqualTo("101");
            store.delete(List.of(id));
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class)).isEqualTo(1);
        } finally {
            jdbc.execute("DROP TABLE IF EXISTS " + table);
        }
    }
}
