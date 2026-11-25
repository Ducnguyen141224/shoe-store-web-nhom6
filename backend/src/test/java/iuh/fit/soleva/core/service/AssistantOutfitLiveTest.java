package iuh.fit.soleva.core.service;
import com.fasterxml.jackson.databind.ObjectMapper;
import iuh.fit.soleva.core.dto.*;
import iuh.fit.soleva.infrastructure.config.AiConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.web.client.RestClient;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.TimeUnit;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
@EnabledIfSystemProperty(named="soleva.ai.outfit.live",matches="true")
@Timeout(value=180,unit=TimeUnit.SECONDS)
class AssistantOutfitLiveTest {
    static ChatClient client() throws Exception {
        var properties = new Properties();
        try (var reader = Files.newBufferedReader(Path.of("src/main/resources/application-local.properties"), StandardCharsets.UTF_8)) { properties.load(reader); }
        var env = new StandardEnvironment();
        var config = new AiConfig();
        var http = RestClient.builder(); config.aiHttpClientCustomizer().customize(http);
        var api = OpenAiApi.builder().baseUrl(env.resolvePlaceholders(properties.getProperty("spring.ai.openai.base-url")))
                .apiKey(env.resolvePlaceholders(properties.getProperty("spring.ai.openai.api-key")))
                .completionsPath(properties.getProperty("spring.ai.openai.chat.completions-path", "/v1/chat/completions"))
                .restClientBuilder(http).build();
        var model = OpenAiChatModel.builder().openAiApi(api)
                .defaultOptions(OpenAiChatOptions.builder().model(env.resolvePlaceholders(properties.getProperty("spring.ai.openai.chat.options.model"))).build()).build();
        return config.assistantChatClient(model);
    }


    @Test void realModelStylesATextOutfitUsingTheCatalog() throws Exception {
        var retrieval=mock(AssistantRetrievalService.class); var catalog=mock(AssistantCatalogReader.class);
        var product=new AssistantComparison.Product(1L,"Canvas White","canvas-white","Sneaker đô thị","Canvas và cao su",
                "Sneaker cổ thấp tối giản, dễ phối quần jean và trang phục hằng ngày","Unisex",new BigDecimal("790000"),
                List.of(new AssistantProduct.AvailableVariant("Trắng","39",5)),List.of());
        when(retrieval.retrieveOutfit(anyString(),any())).thenReturn(new AssistantRetrievalService.Retrieval("MATCHED",List.of(product.card())));
        when(catalog.comparisonProducts(anyList())).thenReturn(List.of(product));
        var service=new AssistantOutfitService(client(),new ObjectMapper(),retrieval,catalog);
        var outfit=service.advise("Phối đồ áo thun trắng quần jean xanh, đi học, dưới 1 triệu, size 39",List.of(),null);
        assertThat(outfit.questions()).isEmpty(); assertThat(outfit.suggestions()).isNotEmpty();
        assertThat(outfit.needs().color()).isNull();
    }
}
