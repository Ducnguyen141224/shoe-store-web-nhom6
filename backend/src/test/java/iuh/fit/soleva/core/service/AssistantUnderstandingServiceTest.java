package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.repository.InteractionRepository;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import java.util.List;
import java.util.Map;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class AssistantUnderstandingServiceTest {
    private final InteractionRepository interactions = mock(InteractionRepository.class);
    private final AssistantUnderstandingService service = new AssistantUnderstandingService(interactions);

    @Test void readsOnlyAuthenticatedUsersHistory() {
        when(interactions.interests(eq(7L),any())).thenReturn(List.of(Map.of("productId",5L,"categoryName","Sneaker","interestScore",8)));
        var profile = service.understand(7L);
        assertThat(profile.status()).isEqualTo("AVAILABLE");
        assertThat(profile.productIds()).containsExactly(5L);
        verify(interactions).interests(eq(7L),any());
    }
    @Test void noHistoryIsNotInvented() {
        when(interactions.interests(eq(7L),any())).thenReturn(List.of());
        assertThat(service.understand(7L).status()).isEqualTo("NO_HISTORY");
    }
    @Test void missingMigrationDoesNotBreakChat() {
        when(interactions.interests(eq(7L),any())).thenThrow(new DataAccessResourceFailureException("offline"));
        var profile = service.understand(7L);
        assertThat(profile.status()).isEqualTo("UNAVAILABLE");
        assertThat(profile.interests()).isEmpty();
    }
}
