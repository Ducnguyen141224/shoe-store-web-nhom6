package iuh.fit.soleva.core.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import iuh.fit.soleva.core.dto.*;
import iuh.fit.soleva.core.repository.*;
import iuh.fit.soleva.infrastructure.config.AiConfig;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.ai.openai.*;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.web.client.RestClient;
import java.io.Reader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Real configured chat model; synthetic catalog/tracking and mocked memory. Never touches user data. */
@EnabledIfSystemProperty(named="soleva.ai.personalization.live",matches="true")
@Timeout(value=150,unit=TimeUnit.SECONDS)
class AssistantPersonalizationLiveTest {
    private static final ObjectMapper JSON=new ObjectMapper();
    private static final List<Map<String,Object>> OBSERVATIONS=new ArrayList<>();

    private void scenario(String name, boolean tracked, String question) throws Exception {
        Properties properties=new Properties();
        try (Reader reader=Files.newBufferedReader(Path.of("src/main/resources/application-local.properties"),StandardCharsets.UTF_8)) {
            properties.load(reader);
        }
        var environment=new StandardEnvironment();
        String base=environment.resolvePlaceholders(properties.getProperty("spring.ai.openai.base-url",""));
        String key=environment.resolvePlaceholders(properties.getProperty("spring.ai.openai.api-key",""));
        String model=environment.resolvePlaceholders(properties.getProperty("spring.ai.openai.chat.options.model",""));
        assertThat(base).as("Configured chat endpoint").isNotBlank();
        assertThat(key.isBlank()).as("A local chat API key must be configured").isFalse();
        var config=new AiConfig();
        var builder=RestClient.builder();
        config.aiHttpClientCustomizer().customize(builder);
        var api=OpenAiApi.builder().baseUrl(base).apiKey(key)
                .completionsPath(properties.getProperty("spring.ai.openai.chat.completions-path","/v1/chat/completions"))
                .restClientBuilder(builder).build();
        var chatModel=OpenAiChatModel.builder().openAiApi(api)
                .defaultOptions(OpenAiChatOptions.builder().model(model).build()).build();

        var events=mock(InteractionRepository.class);
        when(events.interests(eq(AssistantPersonalizationTest.USER),any()))
                .thenReturn(tracked ? AssistantPersonalizationTest.interests() : List.of());
        var retrieval=mock(AssistantRetrievalService.class);
        List<String> queries=new ArrayList<>();
        when(retrieval.retrieve(anyString())).thenAnswer(call -> {
            String query=call.getArgument(0); queries.add(query);
            boolean school=AssistantSearchConstraints.normalize(query).contains("di hoc");
            var product=new AssistantProduct(school ? 102L : 101L,school ? "Test School White" : "Test Runner",
                    school ? "test-school-white" : "test-runner",new BigDecimal(school ? "790000" : "1190000"),
                    List.of(new AssistantProduct.AvailableVariant("Trắng","40",10)));
            return new AssistantRetrievalService.Retrieval("MATCHED",List.of(product));
        });
        var service=new AssistantService(config.assistantChatClient(chatModel),retrieval,JSON,
                new AssistantUnderstandingService(events),mock(AssistantCatalogReader.class),AssistantPersonalizationTest.memory());
        var observation=new LinkedHashMap<String,Object>();
        observation.put("case",name); observation.put("question",question); observation.put("trackingFixture",tracked);
        try {
            var answer=service.chat(new AssistantChatRequest(question,List.of(),0L),AssistantPersonalizationTest.USER);
            observation.put("queries",queries); observation.put("reply",answer.reply());
            observation.put("understandingStatus",answer.understandingStatus());
            observation.put("retrievalStatus",answer.retrievalStatus()); observation.put("cards",answer.products().size());
            observation.put("personalHintAppended",queries.stream().anyMatch(q->q.contains("Danh mục quan tâm:")));
            observation.put("currentBudgetRespected",answer.products().stream().allMatch(p->!name.equals("explicit_override") || p.price().compareTo(new BigDecimal("900000"))<=0));
        } catch (Exception error) {
            observation.put("errorClass",error.getClass().getSimpleName());
        }
        OBSERVATIONS.add(observation);
        // Save observations even when a provider/model expectation fails. Never include config values or keys.
        Files.createDirectories(Path.of("target"));
        JSON.writerWithDefaultPrettyPrinter().writeValue(Path.of("target/personalization-live-results.json").toFile(),OBSERVATIONS);
        System.out.println("PERSONALIZATION_CASE="+name+" searched="+!queries.isEmpty()
                +" personalized="+observation.get("personalHintAppended")+" cards="+observation.get("cards"));
        assertThat(observation).as("Live model completed; details in target/personalization-live-results.json").doesNotContainKey("errorClass");
        if (name.equals("with_tracking")) {
            assertThat(observation.get("personalHintAppended")).as("Vague personal recommendation should use the supplied tracking category").isEqualTo(true);
        } else if (name.equals("no_tracking")) {
            assertThat(observation.get("understandingStatus")).isEqualTo("NO_HISTORY");
            assertThat(observation.get("cards")).as("New user with no preferences should be asked for their needs first").isEqualTo(0);
            assertThat(queries).as("Clarification must not query a generic catalog").isEmpty();
            assertThat(observation.get("reply").toString()).contains("ngân sách").doesNotContain("Dựa trên sở thích của bạn");
        } else {
            assertThat(queries).as("An explicit search should call catalog search").isNotEmpty();
            assertThat(observation.get("currentBudgetRespected")).isEqualTo(true);
        }
    }

    @Test void exactQuestionWithTracking() throws Exception {
        scenario("with_tracking",true,AssistantPersonalizationTest.QUESTION);
    }
    @Test void exactQuestionWithoutTracking() throws Exception {
        scenario("no_tracking",false,AssistantPersonalizationTest.QUESTION);
    }
    @Test void explicitNeedsOverridePastInterests() throws Exception {
        scenario("explicit_override",true,"Lần này tôi không cần giày chạy bộ. Tìm giày đi học dưới 900k màu trắng size 40.");
    }
}
