package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.InteractionRequest;
import iuh.fit.soleva.core.repository.InteractionRepository;
import iuh.fit.soleva.core.repository.ProductRepository;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import java.util.UUID;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class InteractionServiceTest {
    private final InteractionRepository events = mock(InteractionRepository.class);
    private final ProductRepository products = mock(ProductRepository.class);
    private final InteractionService service = new InteractionService(events, products);

    @Test void serverSuppliedUserOwnsTheEvent() {
        when(products.existsById(5L)).thenReturn(true);
        var event = new InteractionRequest(UUID.randomUUID(), InteractionRequest.EventType.PRODUCT_VIEW, 5L);
        service.record(7L, event);
        verify(events).insert(7L, event);
    }
    @Test void invalidProductIsNotRecorded() {
        assertThatThrownBy(() -> service.record(7L, new InteractionRequest(UUID.randomUUID(),
                InteractionRequest.EventType.CART_ADD, 999L))).isInstanceOf(ResponseStatusException.class);
        verifyNoInteractions(events);
    }
    @Test void summaryHasBoundedDateRange() {
        assertThatThrownBy(() -> service.summary(365)).isInstanceOf(ResponseStatusException.class);
        verifyNoInteractions(events);
    }
}
