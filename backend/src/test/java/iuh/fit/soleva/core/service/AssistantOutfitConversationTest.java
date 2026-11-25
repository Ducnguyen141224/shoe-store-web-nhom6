package iuh.fit.soleva.core.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import iuh.fit.soleva.core.dto.*;
import iuh.fit.soleva.core.model.AssistantConversation;
import iuh.fit.soleva.core.repository.AssistantMemoryRepository;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import java.math.BigDecimal;
import java.util.List;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AssistantOutfitConversationTest {
    @Test void uploadedOutfitAndFollowUpAreStoredAndReloadedWithTheOwnerImageReference() throws Exception {
        var client = mock(ChatClient.class); var retrieval = mock(AssistantRetrievalService.class);
        var catalog = mock(AssistantCatalogReader.class); var memory = mock(AssistantMemoryRepository.class);
        var outfits = mock(AssistantOutfitService.class); var json = new ObjectMapper();
        var service = new AssistantService(client, retrieval, json, mock(AssistantUnderstandingService.class), catalog, memory, outfits);
        var product = new AssistantComparison.Product(1L,"Canvas","canvas","Sneaker","Vải","Giày đi phố","Unisex",new BigDecimal("790000"),
                List.of(new AssistantProduct.AvailableVariant("Trắng","39",3)),List.of());
        var outfit = new AssistantOutfit(new AssistantOutfit.Profile("Áo đỏ quần xanh",List.of(new AssistantOutfit.Garment("Áo","đỏ")),"casual"),
                AssistantComparisonService.needs(List.of("Đi học dưới 1 triệu size 39")),List.of(new AssistantOutfit.Suggestion(product,"Trắng","39","Phối trung tính",List.of("Giày đi phố"))),List.of(),List.of(),"MATCHED", AssistantOutfit.StylingPreference.ELEGANT);
        when(memory.load(7L,false)).thenReturn(new AssistantMemoryRepository.Snapshot(0,AssistantConversation.empty()));
        when(outfits.advise(anyString(),any(),eq(7L),anyList(),any())).thenReturn(outfit);
        when(outfits.reply(outfit)).thenReturn("Sole gợi ý Canvas");
        String image = "00000000-0000-0000-0000-000000000007.png";
        var result = service.chat(new AssistantChatRequest("Phối đồ theo ảnh",List.of(),0L,image),7L);
        assertThat(result.outfit()).isEqualTo(outfit);
        var state = org.mockito.ArgumentCaptor.forClass(AssistantConversation.class);
        verify(memory).save(eq(7L),eq(0L),state.capture());
        var reloaded = json.readValue(json.writeValueAsString(state.getValue()),AssistantConversation.class);
        assertThat(reloaded.messages().getFirst().outfitImageId()).isEqualTo(image);
        assertThat(reloaded.messages().getLast().outfit()).isEqualTo(outfit);
        assertThat(reloaded.messages().getLast().outfit().stylingPreference()).isEqualTo(AssistantOutfit.StylingPreference.ELEGANT);
        when(memory.load(7L,false)).thenReturn(new AssistantMemoryRepository.Snapshot(1,reloaded));
        service.chat(new AssistantChatRequest("Ngân sách tối đa 800 nghìn",List.of(),1L),7L);
        verify(outfits).advise(eq("Ngân sách tối đa 800 nghìn"),isNull(),eq(7L),anyList(),eq(outfit));
        verifyNoInteractions(client);
    }

    @Test void photoThenShortStyleAnswerAndBudgetUpdateCanProceedToTheExistingOrderForm() throws Exception {
        var client = mock(ChatClient.class);
        var prompt = mock(ChatClient.ChatClientRequestSpec.class);
        var response = mock(ChatClient.CallResponseSpec.class);
        when(client.prompt()).thenReturn(prompt);
        when(prompt.system(anyString())).thenReturn(prompt);
        when(prompt.messages(anyList())).thenReturn(prompt);
        when(prompt.call()).thenReturn(response);
        when(response.content()).thenReturn(AssistantOutfitServiceTest.PROFILE, AssistantOutfitServiceTest.SELECTION,
                AssistantOutfitServiceTest.SELECTION, "Bạn điền thông tin nhận hàng để Sole chuẩn bị báo giá nhé.");
        var retrieval = mock(AssistantRetrievalService.class);
        var catalog = mock(AssistantCatalogReader.class);
        var memory = mock(AssistantMemoryRepository.class);
        var images = mock(iuh.fit.soleva.infrastructure.storage.AssistantOutfitImageStorage.class);
        when(images.visionPng(7L, "owned.png")).thenReturn(new byte[]{1, 2, 3});
        var json = new ObjectMapper();
        var product = new AssistantComparison.Product(1L, "Canvas", "canvas", "Sneaker", "Vải", "Giày đi phố tối giản",
                "Unisex", new BigDecimal("790000"), List.of(new AssistantProduct.AvailableVariant("Trắng", "39", 3)), List.of());
        when(retrieval.retrieveOutfit(anyString(), any())).thenReturn(new AssistantRetrievalService.Retrieval("MATCHED", List.of(product.card())));
        when(catalog.comparisonProducts(List.of(1L))).thenReturn(List.of(product));
        var understanding = mock(AssistantUnderstandingService.class);
        when(understanding.understand(7L)).thenReturn(new AssistantUnderstandingService.Understanding("NO_HISTORY", List.of()));
        var outfits = new AssistantOutfitService(client, json, retrieval, catalog, images);
        var service = new AssistantService(client, retrieval, json, understanding, catalog, memory, outfits);
        var state = new java.util.concurrent.atomic.AtomicReference<>(new AssistantMemoryRepository.Snapshot(0, AssistantConversation.empty()));
        when(memory.load(7L, false)).thenAnswer(call -> state.get());
        when(memory.save(eq(7L), anyLong(), any())).thenAnswer(call -> {
            long revision = call.<Long>getArgument(1) + 1;
            var restored = json.readValue(json.writeValueAsString(call.getArgument(2)), AssistantConversation.class);
            state.set(new AssistantMemoryRepository.Snapshot(revision, restored));
            return revision;
        });
        var photo = service.chat(new AssistantChatRequest("Phối đồ theo ảnh, đi chơi dưới 1 triệu size 39", List.of(), 0L, "owned.png"), 7L);
        assertThat(photo.outfit().questions()).anyMatch(q -> q.contains("thanh lịch hay"));
        var chosen = service.chat(new AssistantChatRequest("thanh lịch", List.of(), 1L), 7L);
        assertThat(chosen.products()).extracting(AssistantProduct::id).containsExactly(1L);
        assertThat(chosen.outfit().stylingPreference()).isEqualTo(AssistantOutfit.StylingPreference.ELEGANT);
        var budget = service.chat(new AssistantChatRequest("đổi ngân sách tối đa 2 triệu", List.of(), 2L), 7L);
        assertThat(budget.outfit().stylingPreference()).isEqualTo(AssistantOutfit.StylingPreference.ELEGANT);
        assertThat(budget.outfit().needs().maxPrice()).isEqualByComparingTo("2000000");

        var proposal = new AssistantCartProposal(1L, 11L, "Canvas", "Trắng", "39", 1, product.price());
        when(catalog.prepareCart(1L, "Trắng", "39", 1)).thenReturn(proposal);
        doAnswer(call -> {
            assertThat(call.getArgument(0, AssistantTools.class).prepareOrder(1L, "Trắng", "39", 1).get("status")).isEqualTo("AWAITING_DELIVERY");
            return prompt;
        }).when(prompt).tools(any(AssistantTools.class));
        var buy = service.chat(new AssistantChatRequest("Mình mua đôi đầu tiên màu trắng size 39", List.of(), 3L), 7L);
        assertThat(buy.outfit()).isNull();
        assertThat(buy.orderSelection().product()).isEqualTo(proposal);
        assertThat(state.get().state().orderSelection()).isEqualTo(buy.orderSelection());
        verify(images, times(1)).visionPng(7L, "owned.png");
        verify(catalog, times(1)).prepareCart(1L, "Trắng", "39", 1);
    }

    @Test void conversationsSavedBeforeStylePreferencesStillDecode() throws Exception {
        var json = new ObjectMapper();
        var old = json.readValue("""
                {"profile":{"description":"Áo đen quần xám","garments":[],"style":"smart casual"},
                 "needs":null,"suggestions":[],"questions":[],"notices":[],"retrievalStatus":"NOT_SEARCHED"}
                """, AssistantOutfit.class);
        assertThat(old.stylingPreference()).isNull();
        assertThat(old.profile().style()).isEqualTo("smart casual");
    }
}
