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
        var tools = new AssistantTools(retrieval, catalog, "Giày chạy bộ", false, initial);
        assertThat(tools.prepareCartAddition(5L,"Đen","42",1).get("status")).isEqualTo("NOT_REQUESTED");
        verifyNoInteractions(catalog);
    }
    @Test void hallucinatedProductCannotProduceProposal() {
        var tools = new AssistantTools(retrieval, catalog, "", true, initial);
        assertThat(tools.prepareCartAddition(999L,"Đen","42",1).get("status")).isEqualTo("UNKNOWN_PRODUCT");
        verifyNoInteractions(catalog);
    }
    @Test void proposalUsesValidatedLiveDataAndDoesNotDuplicate() {
        var proposal = new AssistantCartProposal(5L, 17L, "Sneaker", "Đen", "42", 1, new BigDecimal("900000"));
        when(catalog.prepareCart(5L,"Đen","42",1)).thenReturn(proposal);
        var tools = new AssistantTools(retrieval, catalog, "", true, initial);
        assertThat(tools.prepareCartAddition(5L,"Đen","42",1).get("status")).isEqualTo("AWAITING_CONFIRMATION");
        tools.prepareCartAddition(5L,"Đen","42",1);
        verify(catalog, times(1)).prepareCart(5L,"Đen","42",1);
        assertThat(tools.proposal()).isEqualTo(proposal);
        assertThat(new AssistantTools(retrieval,catalog,"",true,initial).proposal()).isNull();
    }
    @Test void insufficientStockDoesNotProduceProposal() {
        when(catalog.prepareCart(5L,"Đen","42",2)).thenThrow(new IllegalArgumentException("Không đủ hàng"));
        var tools = new AssistantTools(retrieval,catalog,"",true,initial);
        assertThat(tools.prepareCartAddition(5L,"Đen","42",2).get("status")).isEqualTo("INVALID_SELECTION");
        assertThat(tools.proposal()).isNull();
    }
    @Test void preferencesOnlyAugmentPersonalizedSearchAndCallsAreBounded() {
        when(retrieval.retrieve(anyString())).thenReturn(initial);
        var tools = new AssistantTools(retrieval,catalog,"Chạy bộ",false,initial);
        tools.searchProducts("giày nữ",false);
        verify(retrieval).retrieve("giày nữ");
        tools.searchProducts("gợi ý cho tôi",true);
        verify(retrieval).retrieve("gợi ý cho tôi\nDanh mục quan tâm: Chạy bộ");
        tools.searchProducts("giày",false);
        tools.searchProducts("giày",false);
        verify(retrieval,times(3)).retrieve(anyString());
    }
}
