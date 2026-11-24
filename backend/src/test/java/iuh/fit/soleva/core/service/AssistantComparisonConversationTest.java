package iuh.fit.soleva.core.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import iuh.fit.soleva.core.dto.*;
import iuh.fit.soleva.core.model.AssistantConversation;
import iuh.fit.soleva.core.repository.AssistantMemoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AssistantComparisonConversationTest {
    private final ChatClient client = mock(ChatClient.class);
    private final ChatClient.ChatClientRequestSpec prompt = mock(ChatClient.ChatClientRequestSpec.class);
    private final ChatClient.CallResponseSpec response = mock(ChatClient.CallResponseSpec.class);
    private final AssistantRetrievalService retrieval = mock(AssistantRetrievalService.class);
    private final AssistantUnderstandingService understanding = mock(AssistantUnderstandingService.class);
    private final AssistantCatalogReader catalog = mock(AssistantCatalogReader.class);
    private final AssistantMemoryRepository memory = mock(AssistantMemoryRepository.class);
    private final AssistantService service = new AssistantService(client, retrieval, new ObjectMapper(), understanding, catalog, memory);
    private final List<AssistantComparison.Product> facts = List.of(product(1), product(2), product(3));

    private AssistantComparison.Product product(long id) {
        return new AssistantComparison.Product(id, "Mẫu " + id, "mau-" + id, "Giày đi học", "Canvas", "Đi học",
                "Unisex", new BigDecimal("900000"), List.of(new AssistantProduct.AvailableVariant("Trắng", "40", 3)), List.of());
    }

    @BeforeEach void setup() {
        when(client.prompt()).thenReturn(prompt);
        when(prompt.system(anyString())).thenReturn(prompt);
        when(prompt.messages(anyList())).thenReturn(prompt);
        when(prompt.tools(any(AssistantTools.class))).thenReturn(prompt);
        when(prompt.call()).thenReturn(response);
        when(response.content()).thenReturn("Sole đối chiếu các mẫu và cần biết thêm nhu cầu của bạn.");
        when(understanding.understand(7L)).thenReturn(new AssistantUnderstandingService.Understanding("NO_HISTORY", List.of()));
        when(catalog.comparisonProducts(List.of(1L, 2L, 3L))).thenReturn(facts);
    }

    @Test void comparesSavedProductsBeforeCallingModelAndPersistsTheTable() {
        var state = new AssistantConversation(List.of(), facts.stream().map(AssistantComparison.Product::card).toList(), null, null);
        when(memory.load(7L, false)).thenReturn(new AssistantMemoryRepository.Snapshot(0, state));

        var result = service.chat(new AssistantChatRequest("So sánh tất cả những đôi này", List.of(), 0L), 7L);

        assertThat(result.comparison().products()).hasSize(3);
        assertThat(result.comparison().questions()).hasSize(2);
        verify(prompt, never()).tools(any(AssistantTools.class));
        verifyNoInteractions(retrieval);
        verify(memory).save(eq(7L), eq(0L), argThat(saved -> saved.messages().getLast().comparison().equals(result.comparison())));
    }

    @Test void followsUpWithActualUserNeedsAndRefreshesTheSameProducts() {
        var comparison = new AssistantComparison(facts, AssistantComparisonService.needs(List.of()), List.of(), List.of());
        var state = new AssistantConversation(List.of(new AssistantConversation.Entry("previous", "assistant", "Bạn cần giày để đi làm?",
                List.of(), null, null, comparison)), facts.stream().map(AssistantComparison.Product::card).toList(), null, null);
        when(memory.load(7L, false)).thenReturn(new AssistantMemoryRepository.Snapshot(2, state));

        var result = service.chat(new AssistantChatRequest("Mình đi học, dưới 1 triệu, màu trắng, size 40", List.of(), 2L), 7L);

        assertThat(result.comparison().needs().purpose()).isEqualTo("di hoc");
        assertThat(result.comparison().needs().maxPrice()).isEqualByComparingTo("1000000");
        assertThat(result.comparison().questions()).isEmpty();
        verify(catalog).comparisonProducts(List.of(1L, 2L, 3L));
    }

    @Test void aNewNamedComparisonCanReplaceThePreviousGroup() {
        var old = new AssistantComparison(facts, AssistantComparisonService.needs(List.of()), List.of(), List.of());
        var state = new AssistantConversation(List.of(new AssistantConversation.Entry("previous", "assistant", "Các mẫu cũ",
                List.of(), null, null, old)), facts.stream().map(AssistantComparison.Product::card).toList(), null, null);
        when(memory.load(7L, false)).thenReturn(new AssistantMemoryRepository.Snapshot(1, state));
        when(catalog.comparisonIds("Runner X")).thenReturn(List.of(10L));
        when(catalog.comparisonIds("Runner Y")).thenReturn(List.of(11L));
        when(catalog.comparisonProducts(List.of(10L, 11L))).thenReturn(List.of(product(10), product(11)));
        doAnswer(call -> {
            call.getArgument(0, AssistantTools.class).compareProducts(List.of(), List.of("Runner X", "Runner Y"));
            return prompt;
        }).when(prompt).tools(any(AssistantTools.class));

        var result = service.chat(new AssistantChatRequest("So sánh Runner X và Runner Y", List.of(), 1L), 7L);
        assertThat(result.comparison().products()).extracting(AssistantComparison.Product::id).containsExactly(10L, 11L);
        verify(catalog, never()).comparisonProducts(List.of(1L, 2L, 3L));
    }

    @Test void replaysDailyUseWithThreeProductsThenChangesPurposeAndBudgetWithoutLosingTheGroup() {
        var daily = List.of(dailyProduct(1, "790000"), dailyProduct(2, "990000"), dailyProduct(3, "1290000"));
        when(catalog.comparisonProducts(List.of(1L, 2L, 3L))).thenReturn(daily);
        var previous = new AssistantConversation.Entry("needs", "user",
                "ngân sách khoảng 1 triệu trở xuống, mình đi hằng ngày, màu trắng size 42", List.of(), null, null);
        var state = new AtomicReference<>(new AssistantMemoryRepository.Snapshot(0,
                new AssistantConversation(List.of(previous), daily.stream().map(AssistantComparison.Product::card).toList(), null, null)));
        when(memory.load(7L, false)).thenAnswer(call -> state.get());
        when(memory.save(eq(7L), anyLong(), any())).thenAnswer(call -> {
            long revision = call.<Long>getArgument(1) + 1;
            state.set(new AssistantMemoryRepository.Snapshot(revision, call.getArgument(2)));
            return revision;
        });
        when(response.content()).thenReturn("""
                {"productId":1,"evidence":[{"field":"description","quote":"Giày đi học hằng ngày"}]}
                """);
        var first = service.chat(new AssistantChatRequest("So sánh tất cả những đôi này giúp mình.", List.of(), 0L), 7L);
        assertThat(first.comparison().needs().purpose()).isEqualTo("di hang ngay");
        assertThat(first.comparison().questions()).isEmpty();
        assertThat(first.reply()).contains("so sánh 3 sản phẩm", "2 mẫu đáp ứng", "chất liệu Canvas", "Sole gợi ý Mẫu 1");
        var school = service.chat(new AssistantChatRequest("đi học", List.of(), 1L), 7L);
        assertThat(school.comparison().needs().purpose()).isEqualTo("di hoc");
        var priority = service.chat(new AssistantChatRequest("Mình ưu tiên gọn nhẹ", List.of(), 2L), 7L);
        assertThat(priority.comparison().products()).hasSize(3);
        var cheaper = service.chat(new AssistantChatRequest("Mình đổi ngân sách tối đa 100 nghìn.", List.of(), 3L), 7L);
        assertThat(cheaper.comparison().needs().maxPrice()).isEqualByComparingTo("100000");
        assertThat(cheaper.comparison().products()).hasSize(3).allSatisfy(p -> assertThat(p.limitations()).contains("Vượt ngân sách"));
        assertThat(cheaper.reply()).contains("0 mẫu đáp ứng").doesNotContain("Sole gợi ý");
        verify(response, times(3)).content();
        assertThat(state.get().state().messages().getLast().comparison()).isEqualTo(cheaper.comparison());
    }

    private AssistantComparison.Product dailyProduct(long id, String price) {
        return new AssistantComparison.Product(id, "Mẫu " + id, "mau-" + id, "Sneaker", "Canvas", "Giày đi học hằng ngày",
                "Unisex", new BigDecimal(price), List.of(new AssistantProduct.AvailableVariant("Trắng", "42", 3)), List.of());
    }
}
