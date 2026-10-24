package iuh.fit.soleva;

import iuh.fit.soleva.core.repository.OrderReviewRepository;
import iuh.fit.soleva.core.service.CatalogException;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.BadSqlGrammarException;
import org.springframework.jdbc.core.*;
import java.sql.SQLException;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class OrderReviewRepositoryTest {
    @Test void missingOrderSchemaFailsClosedInsteadOfAcceptingUnverifiedReview() {
        var jdbc = mock(JdbcTemplate.class);
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenThrow(new BadSqlGrammarException("purchase", "select", new SQLException("missing table")));
        assertThatThrownBy(() -> new OrderReviewRepository(jdbc).requireCompletedPurchase(1L, 5L, 10L))
                .isInstanceOfSatisfying(CatalogException.class, e -> {
                    assertThat(e.getStatus()).isEqualTo(503);
                    assertThat(e.getCode()).isEqualTo("PURCHASE_HISTORY_UNAVAILABLE");
                });
    }
}
