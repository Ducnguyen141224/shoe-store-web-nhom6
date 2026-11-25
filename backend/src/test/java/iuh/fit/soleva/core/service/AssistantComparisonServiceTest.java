package iuh.fit.soleva.core.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import iuh.fit.soleva.core.dto.*;
import iuh.fit.soleva.core.model.AssistantConversation;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class AssistantComparisonServiceTest {
    @Test void changedLowerUpperAndRangeBudgetsReplaceEarlierBoundsAcrossTurns() throws Exception {
        var lower = AssistantComparisonService.needs(List.of("Đi chơi dưới 1 triệu size 39", "mình đổi ngân sách từ 1 triệu 5 trở lên"));
        assertThat(lower.minPrice()).isEqualByComparingTo("1500000");
        assertThat(lower.maxPrice()).isNull();
        assertThat(lower.size()).isEqualTo("39");
        var range = AssistantComparisonService.needs(List.of("trên 2 triệu", "từ 800k đến 1tr5", "màu trắng"));
        assertThat(range.minPrice()).isEqualByComparingTo("800000");
        assertThat(range.maxPrice()).isEqualByComparingTo("1500000");
        var upper = AssistantComparisonService.needs(List.of("từ 1tr5 trở lên", "dưới 1 triệu"));
        assertThat(upper.minPrice()).isNull();
        assertThat(upper.maxPrice()).isEqualByComparingTo("1000000");
        var unlimited = AssistantComparisonService.needs(List.of("trên 2 triệu", "không giới hạn ngân sách"));
        assertThat(unlimited.minPrice()).isNull();
        assertThat(unlimited.maxPrice()).isNull();
        assertThat(unlimited.unlimitedBudget()).isTrue();
        var legacy = new ObjectMapper().readValue("{\"purpose\":\"di hoc\",\"maxPrice\":1000000,\"color\":null,\"size\":\"39\",\"gender\":null,\"unlimitedBudget\":false}", AssistantComparison.Needs.class);
        assertThat(legacy.minPrice()).isNull();
        assertThat(legacy.maxPrice()).isEqualByComparingTo("1000000");
    }

    @Test void comparisonExplainsLowerBudgetExclusionsAndAsksAboutReversedRanges() {
        var variants = List.of(new AssistantProduct.AvailableVariant("Trắng", "39", 3));
        when(catalog.comparisonProducts(List.of(1L, 2L))).thenReturn(List.of(product(1, "990000", variants), product(2, "1590000", variants)));
        var result = service.compare(List.of(1L, 2L), List.of(), List.of("Đi chơi dưới 1 triệu size 39", "Từ 1tr5 trở lên"));
        assertThat(result.questions()).isEmpty();
        assertThat(result.products().getFirst().limitations()).contains("Thấp hơn giá tối thiểu đã chọn");
        assertThat(result.products().getLast().limitations()).isEmpty();
        assertThat(service.compare(List.of(1L, 2L), List.of(), List.of("Đi chơi từ 2 triệu đến 1 triệu")).questions())
                .anyMatch(q -> q.contains("tối thiểu đang lớn hơn"));
    }

    private final AssistantCatalogReader catalog = mock(AssistantCatalogReader.class);
    private final AssistantComparisonService service = new AssistantComparisonService(catalog);

    private AssistantComparison.Product product(long id, String price, List<AssistantProduct.AvailableVariant> variants) {
        return new AssistantComparison.Product(id, "Mẫu " + id, "mau-" + id, "Giày đi học", "Canvas",
                "Dùng hằng ngày", "Unisex", new BigDecimal(price), variants, List.of());
    }

    @Test void comparesSeveralProductsAndChecksColorAndSizeOnTheSameVariant() {
        var valid = product(1, "900000", List.of(new AssistantProduct.AvailableVariant("Trắng", "40", 3)));
        var expensive = product(2, "1500000", List.of(new AssistantProduct.AvailableVariant("Trắng", "40", 2)));
        var differentVariants = product(3, "800000", List.of(new AssistantProduct.AvailableVariant("Trắng", "39", 2),
                new AssistantProduct.AvailableVariant("Đen", "40", 5)));
        when(catalog.comparisonProducts(List.of(1L, 2L, 3L))).thenReturn(List.of(valid, expensive, differentVariants));

        var result = service.compare(List.of(1L, 2L, 3L), List.of(),
                List.of("So sánh ba mẫu", "Mình đi học, dưới 1 triệu, màu trắng, size 40"));

        assertThat(result.products()).hasSize(3);
        assertThat(result.questions()).isEmpty();
        assertThat(result.products().get(0).limitations()).isEmpty();
        assertThat(result.products().get(1).limitations()).contains("Vượt ngân sách");
        assertThat(result.products().get(2).limitations()).contains("Không còn tổ hợp màu và size đáp ứng yêu cầu");
    }

    @Test void asksForMissingPurposeAndBudgetAndAcceptsAnswersAcrossTurns() {
        when(catalog.comparisonProducts(List.of(1L, 2L))).thenReturn(List.of(
                product(1, "900000", List.of()), product(2, "800000", List.of())));
        var initial = service.compare(List.of(1L, 2L), List.of(), List.of("So sánh hai đôi này"));
        assertThat(initial.questions()).anyMatch(q -> q.contains("hoạt động"))
                .anyMatch(q -> q.contains("Ngân sách"));

        var updated = service.compare(List.of(1L, 2L), List.of(),
                List.of("So sánh hai đôi này", "Đi học", "1 triệu"));
        assertThat(updated.questions()).isEmpty();
        assertThat(updated.needs().purpose()).isEqualTo("di hoc");
        assertThat(updated.needs().maxPrice()).isEqualByComparingTo("1000000");
        assertThat(updated.products()).allSatisfy(p -> assertThat(p.limitations()).contains("Hiện hết hàng"));
        assertThat(updated.notices()).anyMatch(n -> n.contains("điều chỉnh"));
    }

    @Test void latestRequirementsOverrideEarlierOnesAndExplicitUnlimitedBudgetIsRespected() {
        var needs = AssistantComparisonService.needs(List.of("Đi làm, dưới 2 triệu, màu trắng, size 40",
                "Mình đổi sang đi học, tầm 1 triệu, màu đen, size 39"));
        assertThat(needs.purpose()).isEqualTo("di hoc");
        assertThat(needs.maxPrice()).isEqualByComparingTo("1000000");
        assertThat(needs.color()).isEqualTo("den");
        assertThat(needs.size()).isEqualTo("39");
        var unlimited = AssistantComparisonService.needs(List.of("Ngân sách 1 triệu", "Không giới hạn ngân sách"));
        assertThat(unlimited.maxPrice()).isNull();
        assertThat(unlimited.unlimitedBudget()).isTrue();
        var limitedAgain = AssistantComparisonService.needs(List.of("Không giới hạn ngân sách", "Tầm 900k"));
        assertThat(limitedAgain.maxPrice()).isEqualByComparingTo("900000");
        assertThat(limitedAgain.unlimitedBudget()).isFalse();
    }

    @Test void ambiguousOrMissingNamesAskForClarificationInsteadOfPickingAnArbitraryProduct() {
        when(catalog.comparisonIds("Court")).thenReturn(List.of(1L, 2L));
        when(catalog.comparisonIds("Không có")).thenReturn(List.of());
        when(catalog.comparisonProducts(List.of())).thenReturn(List.of());
        var result = service.compare(List.of(), List.of("Court", "Không có"), List.of());
        assertThat(result.products()).isEmpty();
        assertThat(result.questions()).anyMatch(q -> q.contains("Có nhiều sản phẩm"))
                .anyMatch(q -> q.contains("chưa tìm được"));
    }

    @Test void hiddenProductsAreReportedAndInputSizeIsBounded() {
        when(catalog.comparisonProducts(List.of(1L, 2L))).thenReturn(List.of(product(1, "100000", List.of())));
        var result = service.compare(List.of(1L, 2L, 1L), List.of(), List.of());
        assertThat(result.products()).hasSize(1);
        assertThat(result.notices()).anyMatch(n -> n.contains("ngừng bán"));
        assertThat(result.questions()).anyMatch(q -> q.contains("ít nhất hai"));
        clearInvocations(catalog);
        var excessive = service.compare(java.util.stream.LongStream.rangeClosed(1, 9).boxed().toList(), List.of(), List.of());
        assertThat(excessive.products()).isEmpty();
        assertThat(excessive.questions()).anyMatch(q -> q.contains("tối đa 8"));
        verifyNoInteractions(catalog);
    }

    @Test void ordinalReferencesDoNotBecomeGenderPreferences() {
        var needs = AssistantComparisonService.needs(List.of("So sánh đôi thứ năm với đôi thứ hai"));
        assertThat(needs.gender()).isNull();
        var cards = List.of(product(3, "100000", List.of()).card(), product(9, "200000", List.of()).card(),
                product(12, "300000", List.of()).card());
        assertThat(AssistantComparisonService.references("So sánh đôi đầu tiên, thứ hai và thứ ba", cards))
                .containsExactly(3L, 9L, 12L);
    }

    @Test void conversationsSavedBeforeTheFeatureStillDecodeAndNewComparisonsSurviveReload() throws Exception {
        var mapper = new ObjectMapper();
        String old = """
                {"messages":[{"id":"old","role":"assistant","content":"Xin chào","products":[],
                "cartProposal":null,"orderSelection":null}],"latestProducts":[],"orderSelection":null,"pendingDraftId":null}
                """;
        var restored = mapper.readValue(old, AssistantConversation.class);
        assertThat(restored.messages().getFirst().comparison()).isNull();
        var comparison = new AssistantComparison(List.of(product(1, "900000", List.of())),
                AssistantComparisonService.needs(List.of("Đi học dưới 1 triệu")), List.of(), List.of());
        var answer = new AssistantChatResponse("So sánh", List.of(), "MATCHED", null, "NO_HISTORY", null, null, 1, comparison);
        var updated = restored.append("So sánh", answer, List.of(), null, null);
        var reloaded = mapper.readValue(mapper.writeValueAsString(updated), AssistantConversation.class);
        assertThat(reloaded.messages().getLast().comparison()).isEqualTo(comparison);
    }

    @Test void acceptsOtherExplicitUsesAndBudgetMentionedWithoutASpecialPrefix() {
        var needs = AssistantComparisonService.needs(List.of("Mình mua để đứng bán hàng, 1,5 triệu, size 40"));
        assertThat(needs.purpose()).isEqualTo("đứng bán hàng");
        assertThat(needs.maxPrice()).isEqualByComparingTo("1500000");
        assertThat(AssistantComparisonService.followsUp("Mình chơi cầu lông")).isTrue();
    }

    @Test void incompleteReferencesDoNotSilentlyDiscardNewNamesOrOutOfRangeOrdinals() {
        var cards = List.of(product(1, "900000", List.of()).card(), product(2, "800000", List.of()).card());
        assertThat(AssistantComparisonService.references("So sánh Mẫu 1, Mẫu 2 và Runner X", cards)).isEmpty();
        assertThat(AssistantComparisonService.references("So sánh đôi đầu tiên với đôi thứ năm", cards)).isEmpty();
    }

    @Test void recognizesDailyUseWithoutAskingAgainAndKeepsMoreSpecificPurposes() {
        for (String text : List.of("mình đi hằng ngày", "mang giày hàng ngày", "sử dụng thường ngày")) {
            var needs = AssistantComparisonService.needs(List.of(text));
            assertThat(needs.purpose()).as(text).isEqualTo("di hang ngay");
            assertThat(AssistantComparisonService.followsUp(text)).isTrue();
        }
        assertThat(AssistantComparisonService.needs(List.of("đi học hằng ngày")).purpose()).isEqualTo("di hoc");
        assertThat(AssistantComparisonService.needs(List.of("không đi hằng ngày")).purpose()).isNull();
        when(catalog.comparisonProducts(List.of(1L, 2L))).thenReturn(List.of(
                product(1, "790000", List.of()), product(2, "990000", List.of())));
        var result = service.compare(List.of(1L, 2L), List.of(), List.of(
                "ngân sách khoảng 1 triệu trở xuống, mình đi hằng ngày, màu trắng size 42", "So sánh tất cả những đôi này giúp mình."));
        assertThat(result.needs().purpose()).isEqualTo("di hang ngay");
        assertThat(result.needs().maxPrice()).isEqualByComparingTo("1000000");
        assertThat(result.questions()).isEmpty();
    }

    @Test void priorityAnswersContinueTheComparisonButANewSearchCanFindOtherProducts() {
        assertThat(AssistantComparisonService.followsUp("Mình ưu tiên gọn nhẹ")).isTrue();
        assertThat(AssistantComparisonService.followsUp("Kiểu dáng tối giản")).isTrue();
        assertThat(AssistantComparisonService.followsUp("Rẻ nhất nhé")).isTrue();
        assertThat(AssistantComparisonService.followsUp("Tìm giày rẻ hơn")).isFalse();
    }
}
