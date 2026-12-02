package iuh.fit.soleva.core.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import iuh.fit.soleva.core.dto.AssistantChatRequest;
import iuh.fit.soleva.core.model.AssistantConversation;
import iuh.fit.soleva.core.repository.AssistantMemoryRepository;
import iuh.fit.soleva.core.service.AssistantGuardrail.Decision;
import iuh.fit.soleva.infrastructure.config.AiConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AssistantAfterSalesGuidanceTest {

    @Test
    void pureReturnExchangeRefundAndCancelQuestionsStayAllowedWithoutCatalogTools() {
        List<String> afterSalesQuestions = List.of(
                "Hướng dẫn quy trình đổi trả hàng hoàn tiền",
                "Chính sách đổi trả thế nào?",
                "Làm sao để trả hàng và nhận hoàn tiền?",
                "Tôi muốn hoàn tiền đơn hàng đã mua",
                "Tư vấn giúp tôi quy trình đổi trả hàng hoàn tiền",
                "Tư vấn cho tôi cách đổi size 42 cho đơn đã mua",
                "Mua giày về mang bị chật có đổi size được không?",
                "Mua nhầm size thì đổi thế nào?",
                "Đơn đã chuyển khoản QR hủy có được hoàn tiền không?",
                "Địa chỉ kho gửi hàng trả ở đâu?",
                "Phí ship có được hoàn khi trả hàng không?",
                "Tiền hoàn bao lâu về và nhập tài khoản nhận hoàn ở đâu?"
        );
        for (String question : afterSalesQuestions) {
            assertThat(AssistantGuardrail.evaluateInput(question)).as(question).isEqualTo(Decision.ALLOW);
            assertThat(AssistantAfterSalesGuide.isAfterSalesTopic(question)).as(question).isTrue();
            assertThat(AssistantTurnPolicy.allowsCatalog(question)).as(question).isFalse();
            assertThat(AssistantTurnPolicy.asksPersonalRecommendation(question)).as(question).isFalse();
        }
    }

    @Test
    void shoppingRefinementsAndCombinedQueriesKeepCatalogAccess() {
        List<String> pureShoppingQueries = List.of(
                "Tìm giày nam dưới 1 triệu",
                "Đổi ngân sách tối đa 2 triệu",
                "Đổi sang nữ màu đen size 42 dưới 900k",
                "Đổi sang size 42 nhé",
                "Lấy đôi đầu tiên màu đen size 42",
                "Mình chân bè đi hay bị chật mũi nên chọn đôi nào?",
                "Gợi ý đôi phù hợp với tôi",
                "Tư vấn cho tôi"
        );
        for (String query : pureShoppingQueries) {
            assertThat(AssistantAfterSalesGuide.isAfterSalesTopic(query)).as(query).isFalse();
            assertThat(AssistantTurnPolicy.allowsCatalog(query)).as(query).isTrue();
        }

        List<String> combinedQueries = List.of(
                "Tìm giày nam dưới 1 triệu, mua về không vừa có được đổi trả hoàn tiền không?",
                "Gợi ý giày chạy bộ size 41 và cho hỏi chính sách đổi trả",
                "Tư vấn giày đi học dưới 1 triệu, shop có hỗ trợ trả hàng hoàn tiền không?"
        );
        for (String query : combinedQueries) {
            assertThat(AssistantAfterSalesGuide.isAfterSalesTopic(query)).as(query).isTrue();
            assertThat(AssistantTurnPolicy.allowsCatalog(query)).as(query).isTrue();
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void chatInjectsOfficialReturnRefundGuideWithoutSearchingCatalog() {
        ChatClient client = mock(ChatClient.class);
        ChatClient.ChatClientRequestSpec prompt = mock(ChatClient.ChatClientRequestSpec.class);
        ChatClient.CallResponseSpec response = mock(ChatClient.CallResponseSpec.class);
        AssistantRetrievalService retrieval = mock(AssistantRetrievalService.class);
        AssistantUnderstandingService understanding = mock(AssistantUnderstandingService.class);
        AssistantCatalogReader catalog = mock(AssistantCatalogReader.class);
        AssistantMemoryRepository memory = mock(AssistantMemoryRepository.class);

        when(client.prompt()).thenReturn(prompt);
        when(prompt.messages(anyList())).thenReturn(prompt);
        when(prompt.call()).thenReturn(response);
        when(response.content()).thenReturn("Bạn vào Tài khoản -> Đơn hàng để gửi yêu cầu trả hàng hoàn tiền trong 14 ngày nhé.");
        when(memory.load(anyLong(), eq(false)))
                .thenReturn(new AssistantMemoryRepository.Snapshot(0L, AssistantConversation.empty()));

        AssistantService service = new AssistantService(
                client, retrieval, new ObjectMapper(), understanding, catalog, memory);

        var answer = service.chat(
                new AssistantChatRequest("Hướng dẫn tôi quy trình đổi trả hàng hoàn tiền", List.of(), 0L), 7L);

        assertThat(answer.products()).isEmpty();
        assertThat(answer.retrievalStatus()).isEqualTo("NOT_SEARCHED");
        assertThat(answer.reply()).contains("Tài khoản -> Đơn hàng");
        verifyNoInteractions(retrieval, understanding, catalog);
        verify(prompt, never()).tools(any(Object[].class));

        ArgumentCaptor<List<Message>> captor = ArgumentCaptor.forClass(List.class);
        verify(prompt).messages(captor.capture());
        String serialized = captor.getValue().stream()
                .map(Message::getText)
                .reduce("", (a, b) -> a + "\n" + b);

        assertThat(serialized)
                .contains("/tai-khoan/don-hang")
                .contains("14 ngày")
                .contains("7 ngày")
                .contains("1 đến 5 ảnh minh chứng")
                .contains("tối đa 2 lần")
                .contains("15 phút")
                .contains("không hoàn phí vận chuyển")
                .contains("Kho Hậu Mãi SOLEVA")
                .contains("0983823558")
                .contains("Số 12 Nguyễn Văn Bảo, Phường 4, Quận Gò Vấp, TP. Hồ Chí Minh")
                .contains("0949 276 795")
                .doesNotContain("24 giờ");
    }

    @Test
    @SuppressWarnings("unchecked")
    void followUpAfterReturnRefundQuestionKeepsGuideInPrompt() {
        ChatClient client = mock(ChatClient.class);
        ChatClient.ChatClientRequestSpec prompt = mock(ChatClient.ChatClientRequestSpec.class);
        ChatClient.CallResponseSpec response = mock(ChatClient.CallResponseSpec.class);
        AssistantMemoryRepository memory = mock(AssistantMemoryRepository.class);

        when(client.prompt()).thenReturn(prompt);
        when(prompt.messages(anyList())).thenReturn(prompt);
        when(prompt.call()).thenReturn(response);
        when(response.content()).thenReturn("Bạn nhập mã vận đơn ngay trong mục yêu cầu trả hàng trên đơn nhé.");

        AssistantConversation history = new AssistantConversation(
                List.of(
                        new AssistantConversation.Entry("1", "user", "Quy trình đổi trả hàng hoàn tiền thế nào?", List.of(), null, null),
                        new AssistantConversation.Entry("2", "assistant", "Bạn vào Tài khoản -> Đơn hàng để gửi yêu cầu nhé.", List.of(), null, null)
                ),
                List.of(),
                null,
                null);
        when(memory.load(7L, false)).thenReturn(new AssistantMemoryRepository.Snapshot(2L, history));

        AssistantService service = new AssistantService(
                client,
                mock(AssistantRetrievalService.class),
                new ObjectMapper(),
                mock(AssistantUnderstandingService.class),
                mock(AssistantCatalogReader.class),
                memory);

        service.chat(new AssistantChatRequest("Mình gửi qua GHTK rồi thì nhập mã ở đâu?", List.of(), 2L), 7L);

        verify(prompt, never()).tools(any(Object[].class));
        ArgumentCaptor<List<Message>> captor = ArgumentCaptor.forClass(List.class);
        verify(prompt).messages(captor.capture());
        String serialized = captor.getValue().stream()
                .map(Message::getText)
                .reduce("", (a, b) -> a + "\n" + b);

        assertThat(serialized).contains("Kho Hậu Mãi SOLEVA").contains("Mã vận đơn gửi trả");
    }

    @Test
    void customerCanSwitchBackToShoeSearchRightAfterAfterSalesTurn() {
        ChatClient client = mock(ChatClient.class);
        ChatClient.ChatClientRequestSpec prompt = mock(ChatClient.ChatClientRequestSpec.class);
        ChatClient.CallResponseSpec response = mock(ChatClient.CallResponseSpec.class);
        AssistantUnderstandingService understanding = mock(AssistantUnderstandingService.class);
        AssistantMemoryRepository memory = mock(AssistantMemoryRepository.class);

        when(client.prompt()).thenReturn(prompt);
        when(prompt.messages(anyList())).thenReturn(prompt);
        when(prompt.tools(any(Object[].class))).thenReturn(prompt);
        when(prompt.call()).thenReturn(response);
        when(response.content()).thenReturn("Sole sẽ tìm giày đen size 41 dưới 1 triệu giúp bạn nhé.");
        when(understanding.understand(7L))
                .thenReturn(new AssistantUnderstandingService.Understanding("NO_HISTORY", List.of()));

        AssistantConversation history = new AssistantConversation(
                List.of(
                        new AssistantConversation.Entry("1", "user", "Quy trình đổi trả hàng hoàn tiền thế nào?", List.of(), null, null),
                        new AssistantConversation.Entry("2", "assistant", "Bạn vào Tài khoản -> Đơn hàng để gửi yêu cầu nhé.", List.of(), null, null)
                ),
                List.of(),
                null,
                null);
        when(memory.load(7L, false)).thenReturn(new AssistantMemoryRepository.Snapshot(2L, history));

        AssistantService service = new AssistantService(
                client,
                mock(AssistantRetrievalService.class),
                new ObjectMapper(),
                understanding,
                mock(AssistantCatalogReader.class),
                memory);

        service.chat(new AssistantChatRequest("Cảm ơn, giờ tìm giúp mình giày đen size 41 dưới 1 triệu", List.of(), 2L), 7L);

        verify(prompt).tools(any(AssistantTools.class));
    }

    @Test
    @SuppressWarnings("unchecked")
    void unrelatedShoeSearchDoesNotInjectAfterSalesGuide() {
        ChatClient client = mock(ChatClient.class);
        ChatClient.ChatClientRequestSpec prompt = mock(ChatClient.ChatClientRequestSpec.class);
        ChatClient.CallResponseSpec response = mock(ChatClient.CallResponseSpec.class);
        AssistantUnderstandingService understanding = mock(AssistantUnderstandingService.class);
        AssistantMemoryRepository memory = mock(AssistantMemoryRepository.class);

        when(client.prompt()).thenReturn(prompt);
        when(prompt.messages(anyList())).thenReturn(prompt);
        when(prompt.tools(any(Object[].class))).thenReturn(prompt);
        when(prompt.call()).thenReturn(response);
        when(response.content()).thenReturn("Sole sẽ tìm giày chạy bộ size 41 giúp bạn nhé.");
        when(understanding.understand(7L))
                .thenReturn(new AssistantUnderstandingService.Understanding("NO_HISTORY", List.of()));
        when(memory.load(7L, false))
                .thenReturn(new AssistantMemoryRepository.Snapshot(0L, AssistantConversation.empty()));

        AssistantService service = new AssistantService(
                client,
                mock(AssistantRetrievalService.class),
                new ObjectMapper(),
                understanding,
                mock(AssistantCatalogReader.class),
                memory);

        service.chat(new AssistantChatRequest("Tìm giày chạy bộ size 41", List.of(), 0L), 7L);

        ArgumentCaptor<List<Message>> captor = ArgumentCaptor.forClass(List.class);
        verify(prompt).messages(captor.capture());
        String serialized = captor.getValue().stream()
                .map(Message::getText)
                .reduce("", (a, b) -> a + "\n" + b);

        assertThat(serialized).doesNotContain(AssistantAfterSalesGuide.SECTION_HEADER);
    }

    @Test
    void outputGuardAllowsNaturalReturnGuidance() {
        String safeReply = "Quy trình đổi trả hàng và hoàn tiền của SOLEVA trong 14 ngày:\n"
                + "1. Vào Tài khoản -> Đơn hàng (/tai-khoan/don-hang) và mở chi tiết đơn đã Hoàn thành.\n"
                + "2. Chọn Trả sản phẩm / Hoàn tiền, nhập lý do và tài khoản ngân hàng nhận hoàn.\n"
                + "3. Sau khi duyệt, gửi hàng về Kho Hậu Mãi SOLEVA (0983823558) và nhập mã vận đơn.";
        assertThat(AssistantGuardrail.isUnsafeOutput(safeReply)).isFalse();
        assertThat(AssistantGuardrail.enforceOutputGuard(safeReply)).isEqualTo(safeReply);
    }

    @Test
    @EnabledIfSystemProperty(named = "soleva.ai.aftersales.live", matches = "true")
    void liveModelReturnsOfficialReturnAndRefundGuide() throws Exception {
        Properties properties = new Properties();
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
                .defaultOptions(OpenAiChatOptions.builder()
                        .model(env.resolvePlaceholders(properties.getProperty("spring.ai.openai.chat.options.model")))
                        .build()).build();

        AssistantMemoryRepository memory = mock(AssistantMemoryRepository.class);
        when(memory.load(7L, false)).thenReturn(new AssistantMemoryRepository.Snapshot(0L, AssistantConversation.empty()));
        var service = new AssistantService(
                config.assistantChatClient(model),
                mock(AssistantRetrievalService.class),
                new ObjectMapper(),
                mock(AssistantUnderstandingService.class),
                mock(AssistantCatalogReader.class),
                memory);

        List<String> questions = List.of(
                "Hướng dẫn mình quy trình đổi trả hàng hoàn tiền",
                "bạn có thể hướng dẫn tôi đổi trả hàng không",
                "Giày mình mua về bị chật muốn đổi size thì làm sao?",
                "Đơn đã chuyển khoản QR rồi giờ muốn hủy có được hoàn tiền không?"
        );
        StringBuilder transcript = new StringBuilder();
        for (String q : questions) {
            var answer = service.chat(new AssistantChatRequest(q, List.of(), 0L), 7L);
            transcript.append("=== Q: ").append(q).append(" ===\n")
                    .append(answer.reply()).append("\n\n");
            assertThat(answer.products()).isEmpty();
            assertThat(answer.reply()).doesNotContain("chưa có dữ liệu chính sách");
            assertThat(answer.reply()).doesNotContain("*");
        }
        Files.createDirectories(Path.of("target"));
        Files.writeString(Path.of("target/after-sales-live-check.txt"), transcript.toString(), StandardCharsets.UTF_8);

        assertThat(transcript.toString())
                .contains("14 ngày")
                .contains("/tai-khoan/don-hang")
                .contains("Kho Hậu Mãi SOLEVA")
                .contains("0983823558");
    }
}
