package iuh.fit.soleva.core.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import iuh.fit.soleva.core.dto.*;
import iuh.fit.soleva.infrastructure.storage.AssistantOutfitImageStorage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AssistantOutfitServiceTest {
    private final ChatClient client = mock(ChatClient.class);
    private final ChatClient.ChatClientRequestSpec prompt = mock(ChatClient.ChatClientRequestSpec.class);
    private final ChatClient.CallResponseSpec response = mock(ChatClient.CallResponseSpec.class);
    private final AssistantRetrievalService retrieval = mock(AssistantRetrievalService.class);
    private final AssistantCatalogReader catalog = mock(AssistantCatalogReader.class);
    private final AssistantOutfitImageStorage images = mock(AssistantOutfitImageStorage.class);
    private final AssistantOutfitService service = new AssistantOutfitService(client, new ObjectMapper(), retrieval, catalog, images);
    static final String PROFILE = """
            {"description":"Áo thun đỏ và quần jean xanh","garments":[{"name":"Áo thun","color":"đỏ"},{"name":"Quần jean","color":"xanh"}],"style":"casual"}
            """;
    static final String SELECTION = """
            {"suggestions":[{"productId":1,"color":"Trắng","strategy":"NEUTRAL","outfitReference":"Áo thun đỏ",
            "evidence":[{"field":"description","quote":"Giày đi phố tối giản"}]}]}
            """;
    private final AssistantComparison.Product product = new AssistantComparison.Product(1L, "Canvas", "canvas", "Sneaker", "Vải",
            "Giày đi phố tối giản", "Unisex", new BigDecimal("790000"), List.of(new AssistantProduct.AvailableVariant("Trắng", "39", 3)), List.of());

    @BeforeEach void setup() {
        when(client.prompt()).thenReturn(prompt); when(prompt.system(anyString())).thenReturn(prompt);
        when(prompt.messages(anyList())).thenReturn(prompt); when(prompt.call()).thenReturn(response);
        when(retrieval.retrieveOutfit(anyString(), any())).thenReturn(new AssistantRetrievalService.Retrieval("MATCHED", List.of(product.card())));
        when(catalog.comparisonProducts(List.of(1L))).thenReturn(List.of(product));
    }

    @Test void clothingColorsDoNotBecomeMandatoryShoeColorsAndRecommendationsUseRealVariants() {
        when(response.content()).thenReturn(PROFILE, SELECTION);
        var result = service.advise("Phối đồ áo màu đỏ quần jean xanh, đi học, dưới 1 triệu, size 39", null, 7, List.of(), null);
        assertThat(result.needs().color()).isNull();
        assertThat(result.suggestions()).hasSize(1);
        assertThat(result.suggestions().getFirst().color()).isEqualTo("Trắng");
        assertThat(result.suggestions().getFirst().reason()).contains("phối màu trung tính", "Áo thun đỏ");
        verify(retrieval).retrieveOutfit(anyString(), argThat(c -> c.color()==null && c.size().equals("39") && c.maxPrice().compareTo(new BigDecimal("1000000"))==0));
    }

    @Test void asksForMissingInformationBeforeSearchingOrInventingProducts() {
        when(response.content()).thenReturn(PROFILE);
        var result = service.advise("Phối đồ áo đỏ quần xanh", null, 7, List.of(), null);
        assertThat(result.questions()).hasSize(3);
        assertThat(result.suggestions()).isEmpty();
        verifyNoInteractions(retrieval);
    }

    @Test void rejectsUnknownIdsUnavailableColorsAndInventedCatalogClaims() {
        when(response.content()).thenReturn(PROFILE, SELECTION.replace("\"Trắng\"", "\"Đỏ\""));
        var wrongColor = service.advise("Phối đồ đi học dưới 1 triệu size 39", null, 7, List.of(), null);
        assertThat(wrongColor.suggestions()).isEmpty();
        when(response.content()).thenReturn(PROFILE, SELECTION.replace("\"productId\":1", "\"productId\":999"));
        assertThat(service.advise("Phối đồ đi học dưới 1 triệu size 39", null, 7, List.of(), null).suggestions()).isEmpty();
        when(response.content()).thenReturn(PROFILE, SELECTION.replace("Giày đi phố tối giản", "Chống nước tuyệt đối"));
        assertThat(service.advise("Phối đồ đi học dưới 1 triệu size 39", null, 7, List.of(), null).suggestions()).isEmpty();
    }

    @Test void budgetFollowUpsReuseTheOutfitAndRecheckPricesWithoutReanalyzingThePhoto() {
        var old = new AssistantOutfit(new AssistantOutfit.Profile("Áo thun đỏ và quần jean xanh", List.of(new AssistantOutfit.Garment("Áo", "đỏ")), "casual"),
                AssistantComparisonService.needs(List.of("Đi học, dưới 1 triệu, size 39")), List.of(), List.of(), List.of(), "MATCHED");
        var result = service.advise("Ngân sách tối đa 100 nghìn", null, 7, List.of("Đi học, dưới 1 triệu, size 39"), old);
        assertThat(result.profile()).isSameAs(old.profile());
        assertThat(result.needs().maxPrice()).isEqualByComparingTo("100000");
        assertThat(result.suggestions()).isEmpty();
        verifyNoInteractions(client, images);
    }

    @Test void photoOutfitFollowUpClearsOldUpperBudgetAndChecksLowerBoundEvenIfRetrievalReturnsCheapProducts() {
        var history = List.of("Đi chơi dưới 1 triệu size 39");
        var old = new AssistantOutfit(new AssistantOutfit.Profile("Áo thun đỏ và quần jean xanh", List.of(new AssistantOutfit.Garment("Áo", "đỏ")), "casual"),
                AssistantComparisonService.needs(history), List.of(), List.of(), List.of(), "MATCHED");
        var result = service.advise("mình đổi ngân sách từ 1 triệu 5 trở lên", null, 7, history, old);
        assertThat(result.profile()).isSameAs(old.profile());
        assertThat(result.questions()).isEmpty();
        assertThat(result.needs().minPrice()).isEqualByComparingTo("1500000");
        assertThat(result.needs().maxPrice()).isNull();
        assertThat(result.suggestions()).isEmpty();
        assertThat(result.retrievalStatus()).isEqualTo("NO_MATCH");
        verify(retrieval).retrieveOutfit(anyString(), argThat(c -> c.maxPrice() == null && c.minPrice().compareTo(new BigDecimal("1500000")) == 0));
        verifyNoInteractions(client, images);
    }

    @Test void explicitShoeColorsAreAppliedAndUnreadableModelOutputIsNotStoredAsAnOutfit() {
        when(response.content()).thenReturn(PROFILE, SELECTION);
        var result = service.advise("Phối đồ áo đỏ quần xanh, giày trắng, đi học, dưới 1 triệu, size 39", null, 7, List.of(), null);
        assertThat(result.needs().color()).isEqualTo("trang");
        when(response.content()).thenReturn("Không thể phân tích ảnh");
        assertThatThrownBy(() -> service.advise("Phối đồ", null, 7, List.of(), null)).isInstanceOf(CatalogException.class);
    }

    @Test void footwearNamesUseSpecificCatalogFactsAndDoNotAssumeAMixedCategoryMeansShoes() {
        for (var example : List.of(
                List.of("Soft Slide", "Giày dép mùa hè", "Dép quai ngang nhẹ, dễ vệ sinh", "dép"),
                List.of("Coast Sandal", "Giày dép mùa hè", "Sandal quai ngang với đế êm", "sandal"),
                List.of("Canvas", "Sneaker đô thị", "Thiết kế tối giản", "giày"),
                List.of("Mẫu mới", "Dép", "Thiết kế tối giản", "dép"),
                List.of("Mẫu chưa rõ", "Giày dép mùa hè", "Thiết kế tối giản", "mẫu"))) {
            var fact = new AssistantComparison.Product(1L, example.get(0), "test", example.get(1), "Cao su", example.get(2),
                    "Unisex", new BigDecimal("790000"), product.variants(), List.of());
            when(catalog.comparisonProducts(List.of(1L))).thenReturn(List.of(fact));
            String selection = SELECTION.replace("Giày đi phố tối giản", example.get(2));
            when(response.content()).thenReturn(PROFILE, selection);
            var result = service.advise("Phối đồ đi chơi dưới 1 triệu size 39", null, 7, List.of(), null);
            assertThat(result.suggestions()).as(example.getFirst()).hasSize(1);
            assertThat(result.suggestions().getFirst().reason()).contains(": " + example.get(3) + " màu Trắng");
            assertThat(service.reply(result)).contains("1 mẫu còn hàng").doesNotContain("mẫu giày còn hàng");
        }
    }

    @Test void slipperTerminologyIsPreservedAcrossAllStylingStrategies() {
        var fact = new AssistantComparison.Product(1L, "Soft Slide", "soft-slide", "Giày dép mùa hè", "Cao su",
                "Dép quai ngang nhẹ", "Unisex", product.price(), product.variants(), List.of());
        when(catalog.comparisonProducts(List.of(1L))).thenReturn(List.of(fact));
        for (String strategy : List.of("TONAL", "CONTRAST", "OCCASION")) {
            String profile = strategy.equals("TONAL") ? PROFILE.replace("đỏ", "trắng") : PROFILE;
            String selection = SELECTION.replace("NEUTRAL", strategy).replace("Giày đi phố tối giản", fact.description());
            if (strategy.equals("TONAL")) selection = selection.replace("đỏ", "trắng");
            when(response.content()).thenReturn(profile, selection);
            var result = service.advise("Phối đồ đi chơi dưới 1 triệu size 39", null, 7, List.of(), null);
            assertThat(result.suggestions()).as(strategy).hasSize(1);
            assertThat(result.suggestions().getFirst().reason()).contains(": dép ").doesNotContain(": giày ");
        }
    }

    @Test void severalShoesInTheSameCategoryHaveExplanationsBasedOnTheirOwnDesigns() {
        var variants = List.of(new AssistantProduct.AvailableVariant("Trắng", "39", 3));
        var first = new AssistantComparison.Product(1L, "Urban Court", "urban", "Sneaker đô thị", "Mesh và cao su",
                "Sneaker cổ thấp với đường nét gọn gàng, dễ phối trang phục.", "Unisex", new BigDecimal("990000"), variants, List.of());
        var second = new AssistantComparison.Product(2L, "Canvas Weekend", "canvas", "Sneaker đô thị", "Canvas và cao su",
                "Giày đi phố phong cách tối giản, gọn nhẹ và dễ kết hợp.", "Unisex", new BigDecimal("790000"), variants, List.of());
        when(retrieval.retrieveOutfit(anyString(), any())).thenReturn(new AssistantRetrievalService.Retrieval("MATCHED", List.of(first.card(), second.card())));
        when(catalog.comparisonProducts(List.of(1L, 2L))).thenReturn(List.of(first, second));
        String selection = """
                {"suggestions":[
                {"productId":1,"color":"Trắng","strategy":"OCCASION","outfitReference":"Áo thun đỏ","evidence":[{"field":"category","quote":"Sneaker đô thị"}]},
                {"productId":2,"color":"Trắng","strategy":"NEUTRAL","outfitReference":"Quần jean xanh","evidence":[{"field":"description","quote":"Giày đi phố phong cách tối giản, gọn nhẹ và dễ kết hợp."}]}]}
                """;
        when(response.content()).thenReturn(PROFILE, selection);
        var result = service.advise("Phối đồ đi chơi dưới 1 triệu size 39", null, 7, List.of(), null);
        assertThat(result.suggestions()).hasSize(2);
        assertThat(result.suggestions().getFirst().reason()).contains("Áo thun đỏ", "Urban Court", "cổ thấp với đường nét gọn gàng");
        assertThat(result.suggestions().getLast().reason()).contains("Quần jean xanh", "Canvas Weekend", "phong cách tối giản");
        assertThat(service.reply(result)).contains("Urban Court", "Canvas Weekend", "cổ thấp", "tối giản");
    }
}
