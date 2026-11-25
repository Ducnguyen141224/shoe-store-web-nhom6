package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.AssistantCartProposal;
import iuh.fit.soleva.core.dto.AssistantProduct;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.List;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class AssistantToolsTest {
    private final AssistantRetrievalService retrieval = mock(AssistantRetrievalService.class);
    private final AssistantCatalogReader catalog = mock(AssistantCatalogReader.class);
    private final AssistantRetrievalService.Retrieval initial = new AssistantRetrievalService.Retrieval("MATCHED",
            List.of(new AssistantProduct(5L, "Sneaker", "sneaker", new BigDecimal("900000"), List.of())));

    @Test void noCartActionWithoutExplicitRequest() {
        var tools = new AssistantTools(retrieval, catalog, List.of(), false, initial);
        assertThat(tools.prepareCartAddition(5L,"Đen","42",1).get("status")).isEqualTo("NOT_REQUESTED");
        verifyNoInteractions(catalog);
    }
    @Test void hallucinatedProductCannotProduceProposal() {
        var tools = new AssistantTools(retrieval, catalog, List.of(), true, initial);
        assertThat(tools.prepareCartAddition(999L,"Đen","42",1).get("status")).isEqualTo("UNKNOWN_PRODUCT");
        verifyNoInteractions(catalog);
    }
    @Test void proposalUsesValidatedLiveDataAndDoesNotDuplicate() {
        var proposal = new AssistantCartProposal(5L, 17L, "Sneaker", "Đen", "42", 1, new BigDecimal("900000"));
        when(catalog.prepareCart(5L,"Đen","42",1)).thenReturn(proposal);
        var tools = new AssistantTools(retrieval, catalog, List.of(), true, initial);
        assertThat(tools.prepareCartAddition(5L,"Đen","42",1).get("status")).isEqualTo("AWAITING_CONFIRMATION");
        tools.prepareCartAddition(5L,"Đen","42",1);
        verify(catalog, times(1)).prepareCart(5L,"Đen","42",1);
        assertThat(tools.proposal()).isEqualTo(proposal);
        assertThat(new AssistantTools(retrieval,catalog,List.of(),true,initial).proposal()).isNull();
    }
    @Test void insufficientStockDoesNotProduceProposal() {
        when(catalog.prepareCart(5L,"Đen","42",2)).thenThrow(new IllegalArgumentException("Không đủ hàng"));
        var tools = new AssistantTools(retrieval,catalog,List.of(),true,initial);
        assertThat(tools.prepareCartAddition(5L,"Đen","42",2).get("status")).isEqualTo("INVALID_SELECTION");
        assertThat(tools.proposal()).isNull();
    }
    @Test void trackingIsServerOwnedAndCallsAreBounded() {
        when(retrieval.retrieve(anyString(), anyList(), any())).thenReturn(initial);
        var tools = new AssistantTools(retrieval,catalog,List.of(5L, 8L),false,initial);
        tools.searchProducts("giày nữ");
        verify(retrieval).retrieve(eq("giày nữ"), eq(List.of(5L, 8L)), any());
        tools.searchProducts("gợi ý cho tôi");
        verify(retrieval).retrieve(eq("gợi ý cho tôi"), eq(List.of(5L, 8L)), any());
        tools.searchProducts("giày");
        tools.searchProducts("giày");
        verify(retrieval,times(3)).retrieve(anyString(), anyList(), any());
    }
    @Test void modelCannotDropOrReplaceExplicitUserConstraints() {
        when(retrieval.retrieve(anyString(), anyList(), any())).thenReturn(initial);
        var tools = new AssistantTools(retrieval, catalog, List.of(5L), false, initial);
        tools.constrainSearch("Giày nữ màu đen size 40 dưới 1tr");
        tools.searchProducts("Giày nam màu trắng size 42 dưới 2 triệu");
        verify(retrieval).retrieve(eq("Giày nam màu trắng size 42 dưới 2 triệu"), eq(List.of(5L)), argThat(c ->
                c.gender() == iuh.fit.soleva.core.entity.Product.Gender.FEMALE
                        && "den".equals(c.color()) && "40".equals(c.size())
                        && c.maxPrice().intValue() == 1000000 && c.exclusivePrice()));
    }
}
