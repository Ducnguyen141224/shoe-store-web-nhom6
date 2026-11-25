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
                AssistantComparisonService.needs(List.of("Đi học dưới 1 triệu size 39")),List.of(new AssistantOutfit.Suggestion(product,"Trắng","39","Phối trung tính",List.of("Giày đi phố"))),List.of(),List.of(),"MATCHED");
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
        when(memory.load(7L,false)).thenReturn(new AssistantMemoryRepository.Snapshot(1,reloaded));
        service.chat(new AssistantChatRequest("Ngân sách tối đa 800 nghìn",List.of(),1L),7L);
        verify(outfits).advise(eq("Ngân sách tối đa 800 nghìn"),isNull(),eq(7L),anyList(),eq(outfit));
        verifyNoInteractions(client);
    }
}
