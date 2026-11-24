package iuh.fit.soleva.core.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import iuh.fit.soleva.core.dto.*;
import iuh.fit.soleva.core.model.AssistantConversation;
import iuh.fit.soleva.core.repository.AssistantMemoryRepository;
import iuh.fit.soleva.infrastructure.config.AiConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Real configured model with synthetic catalog/memory. Never queries or changes the user's database. */
@EnabledIfSystemProperty(named = "soleva.ai.comparison.live", matches = "true")
@Timeout(value = 150, unit = TimeUnit.SECONDS)
class AssistantComparisonLiveTest {
    @Test void resolvesThreeNamedProductsAsksNeedsAndRecommendsAfterTheAnswer() throws Exception {
        var properties = new Properties();
        try (var reader = Files.newBufferedReader(Path.of("src/main/resources/application-local.properties"), StandardCharsets.UTF_8)) {
            properties.load(reader);
        }
        var env = new StandardEnvironment();
        var config = new AiConfig();
        var http = RestClient.builder();
        config.aiHttpClientCustomizer().customize(http);
        var api = OpenAiApi.builder()
                .baseUrl(env.resolvePlaceholders(properties.getProperty("spring.ai.openai.base-url")))
                .apiKey(env.resolvePlaceholders(properties.getProperty("spring.ai.openai.api-key")))
                .completionsPath(properties.getProperty("spring.ai.openai.chat.completions-path", "/v1/chat/completions"))
                .restClientBuilder(http).build();
        var model = OpenAiChatModel.builder().openAiApi(api)
                .defaultOptions(OpenAiChatOptions.builder().model(env.resolvePlaceholders(properties.getProperty("spring.ai.openai.chat.options.model"))).build()).build();
        var catalog = mock(AssistantCatalogReader.class);
        var facts = List.of(product(101, "Sole Test School", "790000", "Giày canvas đi học hằng ngày", "39"),
                product(102, "Sole Test Runner", "1590000", "Giày chạy bộ", "39"),
                product(103, "Sole Test Court", "890000", "Giày casual đi học", "42"));
        for (var p : facts) when(catalog.comparisonIds(p.name())).thenReturn(List.of(p.id()));
        when(catalog.comparisonProducts(anyList())).thenAnswer(call -> {
            List<Long> ids = call.getArgument(0);
            return ids.stream().flatMap(id -> facts.stream().filter(p -> p.id().equals(id))).toList();
        });
        var memory = mock(AssistantMemoryRepository.class);
        var state = new AtomicReference<>(new AssistantMemoryRepository.Snapshot(0, AssistantConversation.empty()));
        when(memory.load(7L, false)).thenAnswer(call -> state.get());
        when(memory.save(eq(7L), anyLong(), any())).thenAnswer(call -> {
            long revision = call.<Long>getArgument(1) + 1;
            state.set(new AssistantMemoryRepository.Snapshot(revision, call.getArgument(2)));
            return revision;
        });
        var understanding = mock(AssistantUnderstandingService.class);
        when(understanding.understand(7L)).thenReturn(new AssistantUnderstandingService.Understanding("NO_HISTORY", List.of()));
        var json = new ObjectMapper();
        var service = new AssistantService(config.assistantChatClient(model), mock(AssistantRetrievalService.class), json, understanding, catalog, memory);
        var first = service.chat(new AssistantChatRequest("So sánh Sole Test School, Sole Test Runner và Sole Test Court giúp mình", List.of(), 0L), 7L);
        assertThat(first.comparison()).isNotNull();
        assertThat(first.comparison().products()).hasSize(3);
        assertThat(first.comparison().questions()).hasSize(2);
        var second = service.chat(new AssistantChatRequest("Mình đi học, dưới 1 triệu, màu trắng, size 39", List.of(), 1L), 7L);
        assertThat(second.comparison().questions()).isEmpty();
        assertThat(second.comparison().products().stream().filter(p -> p.limitations().isEmpty()).map(AssistantComparison.Product::name))
                .containsExactly("Sole Test School");
        assertThat(second.reply()).contains("Sole Test School");
        json.writerWithDefaultPrettyPrinter().writeValue(Path.of("target/comparison-live-results.json").toFile(), List.of(first, second));
    }

    private AssistantComparison.Product product(long id, String name, String price, String description, String size) {
        return new AssistantComparison.Product(id, name, "test-" + id, "Giày sneaker", "Vải", description,
                "Unisex", new BigDecimal(price), List.of(new AssistantProduct.AvailableVariant("Trắng", size, 5)), List.of());
    }
}
