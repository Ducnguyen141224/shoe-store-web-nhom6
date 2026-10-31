package iuh.fit.soleva.infrastructure;

import iuh.fit.soleva.infrastructure.config.AssistantRagConfig;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.http.client.reactive.ClientHttpConnector;
import static org.mockito.Mockito.*;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class GeminiEmbeddingConfigTest {
    @Test void embeddingGoesToGoogleWithItsOwnKeyAndModel() {
        var builder = RestClient.builder();
        var server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/openai/embeddings"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer test-gemini-key"))
                .andExpect(jsonPath("$.model").value("gemini-embedding-001"))
                .andExpect(jsonPath("$.dimensions").value(3072))
                .andExpect(jsonPath("$.input[0]").value("Giày nhẹ đi học"))
                .andRespond(withSuccess("""
                        {"object":"list","data":[{"object":"embedding","index":0,"embedding":[0.1,0.2,0.3]}],
                         "model":"gemini-embedding-001","usage":{"prompt_tokens":4,"total_tokens":4}}
                        """, MediaType.APPLICATION_JSON));
        // OpenAiApi also constructs an unused streaming client. Keep this HTTP mock test socket-free.
        var webBuilder = WebClient.builder().clientConnector(mock(ClientHttpConnector.class));
        try (var webClient = mockStatic(WebClient.class)) {
            webClient.when(WebClient::builder).thenReturn(webBuilder);
            var model = new AssistantRagConfig().catalogEmbeddingModel(builder,
                    "https://generativelanguage.googleapis.com", "/v1beta/openai/embeddings",
                    "test-gemini-key", "gemini-embedding-001", 3072);
            assertThat(model.embed("Giày nhẹ đi học")).containsExactly(0.1f, 0.2f, 0.3f);
        }
        server.verify();
    }

    @Test void missingGeminiKeyHasClearErrorBeforeNetworkCall() {
        assertThatThrownBy(() -> new AssistantRagConfig().catalogEmbeddingModel(RestClient.builder(),
                "https://generativelanguage.googleapis.com", "/v1beta/openai/embeddings", "", "gemini-embedding-001", 3072))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("GEMINI_API_KEY");
    }
}
