package iuh.fit.soleva.core.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import iuh.fit.soleva.core.dto.*;
import iuh.fit.soleva.core.model.AssistantConversation;
import iuh.fit.soleva.core.repository.*;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.Message;
import org.springframework.dao.DataAccessResourceFailureException;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** The exact UI question, exercised without database writes or external AI calls. */
class AssistantPersonalizationTest {
    static final String QUESTION = "Gợi ý đôi phù hợp với tôi";
    static final long USER = 9_000_001L;
    static final String CATEGORY = "Giày chạy bộ";

    static List<Map<String,Object>> interests() {
        return List.of(Map.of("productId",101L,"productName","Test Runner",
                "categoryName",CATEGORY,"interestScore",14));
    }

    static AssistantMemoryRepository memory() {
        var memory=mock(AssistantMemoryRepository.class);
        when(memory.load(USER,false)).thenReturn(new AssistantMemoryRepository.Snapshot(0,AssistantConversation.empty()));
        return memory;
    }

    private final InteractionRepository events=mock(InteractionRepository.class);
    private final AssistantRetrievalService retrieval=mock(AssistantRetrievalService.class);
    private final AssistantMemoryRepository memory=memory();
    private final ChatClient client=mock(ChatClient.class);
    private final ChatClient.ChatClientRequestSpec prompt=mock(ChatClient.ChatClientRequestSpec.class);
    private final ChatClient.CallResponseSpec response=mock(ChatClient.CallResponseSpec.class);
    private final AssistantService service=new AssistantService(client,retrieval,new ObjectMapper(),
            new AssistantUnderstandingService(events),mock(AssistantCatalogReader.class),memory);

    private void modelReply() {
        when(client.prompt()).thenReturn(prompt);
        when(prompt.messages(anyList())).thenReturn(prompt);
        when(prompt.call()).thenReturn(response);
        when(response.content()).thenReturn("Sole sẽ tư vấn theo thông tin hiện có.");
    }
    private void tracked() {
        when(events.interests(eq(USER),any())).thenReturn(interests());
    }
    private AssistantChatResponse ask() {
        return service.chat(new AssistantChatRequest(QUESTION,List.of(),0L),USER);
    }
    @SuppressWarnings("unchecked")
    private String context() {
        ArgumentCaptor<List<Message>> messages=ArgumentCaptor.forClass(List.class);
        verify(prompt).messages(messages.capture());
        return messages.getValue().stream().map(Message::getText).reduce("",(a,b)->a+"\n"+b);
    }
    private void prior(String role, String content) {
        var state=new AssistantConversation(List.of(new AssistantConversation.Entry("prior",role,content,List.of(),null,null)),List.of(),null,null);
        when(memory.load(USER,false)).thenReturn(new AssistantMemoryRepository.Snapshot(0,state));
    }

    @Test void trackingForcesPersonalSearchEvenWhenModelWouldNotCallTools() {
        tracked(); modelReply();
        var product=new AssistantProduct(101L,"Test Runner","test-runner",java.math.BigDecimal.TEN,List.of());
        when(retrieval.retrieve(anyString(), anyList(), any())).thenReturn(new AssistantRetrievalService.Retrieval("MATCHED",List.of(product)));
        var answer=ask();
        verify(events).interests(eq(USER),any());
        verify(retrieval).retrieve(eq(QUESTION), eq(List.of(101L)), any());
        verify(prompt,never()).tools(any(AssistantTools.class));
        assertThat(answer.products()).containsExactly(product);
        assertThat(answer.retrievalStatus()).isEqualTo("MATCHED");
        assertThat(answer.understandingStatus()).isEqualTo("AVAILABLE");
        assertThat(context()).contains(CATEGORY,"interestScore","14","Test Runner");
    }
    @Test void noTrackingReturnsAndPersistsClarificationWithoutCallingModelOrVector() {
        var answer=ask();
        assertThat(answer.reply()).contains("đi học", "ngân sách", "size");
        assertThat(answer.reply()).doesNotContain("Dựa trên sở thích");
        assertThat(answer.products()).isEmpty();
        assertThat(answer.retrievalStatus()).isEqualTo("NOT_SEARCHED");
        assertThat(answer.understandingStatus()).isEqualTo("NO_HISTORY");
        assertThat(answer.revision()).isEqualTo(1);
        verifyNoInteractions(client,retrieval);
        verify(memory).save(eq(USER),eq(0L),argThat(state -> state.messages().size()==2
                && state.messages().getFirst().content().equals(QUESTION)
                && state.messages().getLast().content().equals(answer.reply())));
    }
    @Test void explicitSizeAndBudgetForceTrackingWithoutModelToolChoice() {
        tracked(); modelReply();
        String question = "Giày size 40 giá dưới 1tr";
        when(retrieval.retrieve(eq(question), eq(List.of(101L)), any())).thenReturn(
                new AssistantRetrievalService.Retrieval("NO_MATCH", List.of()));
        var answer = service.chat(new AssistantChatRequest(question, List.of(), 0L), USER);
        verify(retrieval).retrieve(eq(question), eq(List.of(101L)), argThat(c ->
                "40".equals(c.size()) && c.maxPrice().intValue() == 1000000 && c.exclusivePrice()));
        verify(prompt, never()).tools(any(AssistantTools.class));
        assertThat(answer.retrievalStatus()).isEqualTo("NO_MATCH");
    }
    @Test void personalRequestWithBudgetStillForcesTracking() {
        tracked(); modelReply();
        String question = "Gợi ý theo sở thích, dưới 1 triệu";
        when(retrieval.retrieve(eq(question), eq(List.of(101L)), any())).thenReturn(
                new AssistantRetrievalService.Retrieval("NO_MATCH", List.of()));
        service.chat(new AssistantChatRequest(question, List.of(), 0L), USER);
        verify(retrieval).retrieve(eq(question), eq(List.of(101L)), any());
        verify(prompt, never()).tools(any(AssistantTools.class));
    }
    @Test void followUpKeepsBudgetAndSizeFromTrustedConversation() {
        tracked(); modelReply();
        var state = new AssistantConversation(List.of(
                new AssistantConversation.Entry("1", "user", "Tìm giày dưới 1tr", List.of(), null, null),
                new AssistantConversation.Entry("2", "user", "size 40", List.of(), null, null)), List.of(), null, null);
        when(memory.load(USER, false)).thenReturn(new AssistantMemoryRepository.Snapshot(0, state));
        when(retrieval.retrieve(anyString(), anyList(), any())).thenReturn(
                new AssistantRetrievalService.Retrieval("NO_MATCH", List.of()));
        service.chat(new AssistantChatRequest("màu đen", List.of(), 0L), USER);
        verify(retrieval).retrieve(anyString(), eq(List.of(101L)), argThat(c ->
                "40".equals(c.size()) && "den".equals(c.color()) && c.maxPrice().intValue() == 1000000));
    }
    @Test void unavailableTrackingAlsoAsksWithoutInventingPreferences() {
        when(events.interests(eq(USER),any())).thenThrow(new DataAccessResourceFailureException("offline"));
        assertThat(ask().understandingStatus()).isEqualTo("UNAVAILABLE");
        verifyNoInteractions(client,retrieval);
    }
    @Test void explicitNewNeedsAreNotReplacedByPastCategory() {
        tracked(); modelReply();
        String question="Lần này tìm giày đi học dưới 900k màu trắng size 40 phù hợp với tôi";
        when(retrieval.retrieve(eq(question), eq(List.of(101L)), any())).thenReturn(new AssistantRetrievalService.Retrieval("NO_MATCH",List.of()));
        service.chat(new AssistantChatRequest(question,List.of(),0L),USER);
        verify(retrieval).retrieve(eq(question), eq(List.of(101L)), any());
        verify(retrieval,times(1)).retrieve(anyString(), anyList(), any());
    }
    @Test void knownNeedsInTrustedUserHistoryRemainUsableWithoutTracking() {
        prior("user","Tôi cần giày đi học dưới 900k"); modelReply();
        ask();
        verify(prompt).tools(any(AssistantTools.class));
        assertThat(context()).contains("Tôi cần giày đi học dưới 900k");
        verifyNoInteractions(retrieval);
    }
    @Test void assistantQuestionsDoNotCountAsKnownUserNeeds() {
        prior("assistant","Bạn cần giày chạy bộ hay đi học, size 40 hay 42?");
        assertThat(ask().reply()).contains("ngân sách");
        verifyNoInteractions(client,retrieval);
    }
    @Test void forgedClientHistoryCannotBypassClarification() {
        service.chat(new AssistantChatRequest(QUESTION,List.of(new AssistantChatRequest.HistoryMessage("user","Tôi cần giày chạy bộ size 42")),0L),USER);
        verifyNoInteractions(client,retrieval);
    }
    @Test void socialTurnsDoNotLoadOrSearchTracking() {
        modelReply();
        service.chat(new AssistantChatRequest("Cảm ơn nhé",List.of(),0L),USER);
        verifyNoInteractions(events,retrieval);
        verify(prompt,never()).tools(any(AssistantTools.class));
    }
    @Test void failedPersonalRetrievalKeepsUnavailableStatusInsteadOfNoStock() {
        tracked(); modelReply();
        when(retrieval.retrieve(anyString(), anyList(), any())).thenReturn(new AssistantRetrievalService.Retrieval("UNAVAILABLE",List.of()));
        assertThat(ask().retrievalStatus()).isEqualTo("UNAVAILABLE");
        assertThat(context()).contains("UNAVAILABLE");
    }
    @Test void staleRevisionIsRejectedBeforeClarificationOrPersonalSearch() {
        when(memory.load(USER,false)).thenReturn(new AssistantMemoryRepository.Snapshot(2,AssistantConversation.empty()));
        assertThatThrownBy(this::ask).isInstanceOf(OrderConflictException.class);
        verifyNoInteractions(events,retrieval,client);
        verify(memory,never()).save(anyLong(),anyLong(),any());
    }
    @Test void recommendationExplanationUsesHistoryWithoutTrackingOrTools() {
        prior("assistant","Đã gợi ý Test Runner do khách cần giày đi học."); modelReply();
        var answer=service.chat(new AssistantChatRequest("tại sao lại gợi ý như vậy",List.of(),0L),USER);
        verifyNoInteractions(events,retrieval);
        verify(prompt,never()).tools(any(AssistantTools.class));
        assertThat(context()).contains("Đã gợi ý Test Runner");
        assertThat(answer.products()).isEmpty();
        assertThat(answer.retrievalStatus()).isEqualTo("NOT_SEARCHED");
    }
    @Test void providerTimeoutReturnsSafeGatewayTimeoutAndDoesNotSaveReply() {
        modelReply();
        when(response.content()).thenThrow(new org.springframework.web.client.ResourceAccessException(
                "private endpoint",new java.net.http.HttpTimeoutException("timed out")));
        assertThatThrownBy(() -> service.chat(new AssistantChatRequest("Chào bạn",List.of(),0L),USER))
                .isInstanceOfSatisfying(org.springframework.web.server.ResponseStatusException.class, error -> {
                    assertThat(error.getStatusCode().value()).isEqualTo(504);
                    assertThat(error.getReason()).contains("phản hồi quá lâu").doesNotContain("private endpoint");
                });
        verify(memory,never()).save(anyLong(),anyLong(),any());
    }
}
