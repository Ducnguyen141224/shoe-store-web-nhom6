package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.repository.ProductCodeRepository;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class ProductCodeServiceTest {
    ProductCodeRepository codes = mock(ProductCodeRepository.class);
    ProductCodeService service = new ProductCodeService(codes);

    @Test void startsAtOneAndFormatsCode() {
        assertThat(service.reserve().code()).isEqualTo("SVL-000001");
        var order=inOrder(codes);
        order.verify(codes).lockLastValue();
        order.verify(codes).highestProductNumber();
        order.verify(codes).saveLastValue(1L);
    }

    @Test void continuesAfterPreviouslyReservedCodes() {
        when(codes.lockLastValue()).thenReturn(42L);
        when(codes.highestProductNumber()).thenReturn(12L);
        assertThat(service.reserve().code()).isEqualTo("SVL-000043");
        verify(codes).saveLastValue(43L);
    }

    @Test void skipsCodesAlreadyEnteredManually() {
        when(codes.lockLastValue()).thenReturn(3L);
        when(codes.highestProductNumber()).thenReturn(900L);
        assertThat(service.reserve().code()).isEqualTo("SVL-000901");
        verify(codes).saveLastValue(901L);
    }
}
