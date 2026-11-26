package iuh.fit.soleva.core.service;
import static iuh.fit.soleva.IntegratedFixtures.*;
import iuh.fit.soleva.core.dto.*;
import iuh.fit.soleva.core.entity.*;
import iuh.fit.soleva.core.repository.*;
import iuh.fit.soleva.infrastructure.mapper.InventoryMapper;
import iuh.fit.soleva.presentation.exception.InsufficientStockException;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InventoryServiceTest {
    @Mock ProductVariantRepository variants;
    @Mock InventoryMovementRepository movements;
    InventoryService service;
    ProductVariant variant;
    @BeforeEach void setup() {
        service=new InventoryService(variants,movements,new InventoryMapper());
        variant=variantFixture(v->{v.setId(10L);v.setSku("TEST-42");v.setStockQuantity(15);v.setStockInitialized(true);v.setActive(true);v.setVersion(0L);});
        var p=new Product();p.setId(1L);variant.setProduct(p);
        var c=new Color();c.setId(2L);variant.setColor(c);
        var s=new ShoeSize();s.setId(3L);variant.setSize(s);
        lenient().when(variants.findAllByIdInOrderByIdAscForUpdate(List.of(10L))).thenReturn(List.of(variant));
    }
    StockDeductRequest deduction(int qty) {return StockDeductRequest.builder().orderId(100L).operationKey("deduct-test-100").items(List.of(new VariantQuantityItem(10L,qty))).build();}
    StockAdjustmentRequest adjustment(int qty) {return StockAdjustmentRequest.builder().variantId(10L).expectedVersion(0L).newQuantity(qty).actorId(7L).operationKey("adjust-test-10").build();}
    @Test void readsStockAndAttributes() {
        when(variants.findById(10L)).thenReturn(Optional.of(variant));
        var r=service.getVariantStock(10L);assertThat(r.getStockQuantity()).isEqualTo(15);assertThat(r.getColorId()).isEqualTo(2L);
    }
    @Test void deductsAndRecordsUniqueRootOperation() {
        service.deductStock(deduction(2));assertThat(variant.getStockQuantity()).isEqualTo(13);
        verify(movements).saveAndFlush(argThat(m->m.getDeltaQuantity()==-2 && "deduct-test-100".equals(m.getOperationKey())));
    }
    @Test void rejectsInsufficientStockWithoutChangingInventory() {
        assertThatThrownBy(()->service.deductStock(deduction(20))).isInstanceOf(InsufficientStockException.class);
        assertThat(variant.getStockQuantity()).isEqualTo(15);verify(movements,never()).saveAndFlush(any());
    }
    @Test void repeatedDeductDoesNotDeductTwice() {
        when(movements.findByOperationKey("deduct-test-100")).thenReturn(Optional.of(InventoryMovement.builder().variantId(10L).orderId(100L).deltaQuantity(-2).reason("ORDER_PLACED").build()));
        service.deductStock(deduction(2));assertThat(variant.getStockQuantity()).isEqualTo(15);verify(movements,never()).saveAndFlush(any());
    }
    @Test void reusedKeyWithDifferentQuantityIsRejected() {
        when(movements.findByOperationKey("deduct-test-100")).thenReturn(Optional.of(InventoryMovement.builder().variantId(10L).orderId(100L).deltaQuantity(-2).reason("ORDER_PLACED").build()));
        assertThatThrownBy(()->service.deductStock(deduction(3))).isInstanceOf(VariantException.class);
        assertThat(variant.getStockQuantity()).isEqualTo(15);
    }
    @Test void restoresAndRecordsPositiveMovement() {
        service.restoreStock(StockRestoreRequest.builder().orderId(100L).operationKey("restore-test-100").items(List.of(new VariantQuantityItem(10L,2))).build());
        assertThat(variant.getStockQuantity()).isEqualTo(17);verify(movements).saveAndFlush(argThat(m->m.getDeltaQuantity()==2));
    }
    @Test void adjustmentUsesLockedVersionAndCorrectDelta() {
        var r=service.adjustStock(adjustment(25),"7");assertThat(r.getStockQuantity()).isEqualTo(25);
        verify(movements).saveAndFlush(argThat(m->m.getDeltaQuantity()==10 && m.getActorId()==7));
    }
    @Test void staleAdjustmentCannotOverwriteConcurrentOrderStock() {
        var r=adjustment(25);r.setExpectedVersion(5L);
        assertThatThrownBy(()->service.adjustStock(r,"7")).isInstanceOf(VariantException.class).hasMessageContaining("đã đổi");
        assertThat(variant.getStockQuantity()).isEqualTo(15);
    }
    @Test void noChangeDoesNotWriteZeroDeltaRejectedByDatabase() {
        service.adjustStock(adjustment(15),"7");verify(movements,never()).saveAndFlush(any());verify(variants,never()).saveAndFlush(any());
    }
    @Test void retryOfSuccessfulAdjustmentDoesNotMoveStockAgain() {
        variant.setStockQuantity(25);variant.setVersion(1L);
        when(movements.findByOperationKey("adjust-test-10")).thenReturn(Optional.of(InventoryMovement.builder().variantId(10L).actorId(7L).deltaQuantity(10).reason("ADJUSTMENT").build()));
        assertThat(service.adjustStock(adjustment(25),"7").getStockQuantity()).isEqualTo(25);verify(movements,never()).saveAndFlush(any());
    }
    @Test void rejectsDeductionOnInactiveVariant() {
        variant.setActive(false);
        assertThatThrownBy(()->service.deductStock(deduction(1))).isInstanceOf(VariantException.class);
        assertThat(variant.getStockQuantity()).isEqualTo(15);verify(movements,never()).saveAndFlush(any());
    }
    @Test void ignoresNonVariantSuffixCollisionsWhenCheckingOperationKey() {
        when(movements.findByOperationKeyStartingWith("deduct-test-100-V")).thenReturn(List.of(
                InventoryMovement.builder().variantId(99L).orderId(999L).deltaQuantity(-1).reason("ORDER_PLACED").operationKey("deduct-test-100-V10-other").build()));
        service.deductStock(deduction(2));
        assertThat(variant.getStockQuantity()).isEqualTo(13);
    }
}
