package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.*;
import iuh.fit.soleva.core.entity.InventoryMovement;
import iuh.fit.soleva.core.entity.ProductVariant;
import iuh.fit.soleva.core.repository.InventoryMovementRepository;
import iuh.fit.soleva.core.repository.ProductVariantRepository;
import iuh.fit.soleva.infrastructure.mapper.InventoryMapper;
import iuh.fit.soleva.presentation.exception.InsufficientStockException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InventoryServiceTest {

    @Mock
    private ProductVariantRepository productVariantRepository;

    @Mock
    private InventoryMovementRepository inventoryMovementRepository;

    @Spy
    private InventoryMapper inventoryMapper;

    @InjectMocks
    private InventoryService inventoryService;

    private ProductVariant sampleVariant;

    @BeforeEach
    void setUp() {
        sampleVariant = ProductVariant.builder()
                .id(10L)
                .productId(1L)
                .colorId(2L)
                .sizeId(3L)
                .sku("SOLEVA-SPEED-BLK-42")
                .stockQuantity(15)
                .active(true)
                .version(0L)
                .build();
    }

    @Test
    @DisplayName("T01: Lấy tồn kho của biến thể chính xác")
    void getVariantStock_Success() {
        when(productVariantRepository.findById(10L)).thenReturn(Optional.of(sampleVariant));

        VariantStockResponse response = inventoryService.getVariantStock(10L);

        assertThat(response).isNotNull();
        assertThat(response.getSku()).isEqualTo("SOLEVA-SPEED-BLK-42");
        assertThat(response.getStockQuantity()).isEqualTo(15);
        assertThat(response.getColorId()).isEqualTo(2L);
        assertThat(response.getSizeId()).isEqualTo(3L);
    }

    @Test
    @DisplayName("T02: Trừ tồn kho thành công khi số lượng đủ")
    void deductStock_Success() {
        StockDeductRequest request = StockDeductRequest.builder()
                .orderId(100L)
                .orderCode("ORD-20261021-001")
                .operationKey("OP-DEDUCT-100")
                .items(List.of(new VariantQuantityItem(10L, 2)))
                .build();

        when(inventoryMovementRepository.existsByOperationKey("OP-DEDUCT-100")).thenReturn(false);
        when(productVariantRepository.findAllByIdInOrderByIdAscForUpdate(List.of(10L)))
                .thenReturn(List.of(sampleVariant));

        inventoryService.deductStock(request);

        assertThat(sampleVariant.getStockQuantity()).isEqualTo(13);
        verify(productVariantRepository, times(1)).save(sampleVariant);
        verify(inventoryMovementRepository, times(1)).save(any(InventoryMovement.class));
    }

    @Test
    @DisplayName("T02: Trừ tồn kho thất bại khi khách mua vượt quá số lượng tồn")
    void deductStock_ThrowsInsufficientStockException() {
        StockDeductRequest request = StockDeductRequest.builder()
                .orderId(101L)
                .orderCode("ORD-20261021-002")
                .operationKey("OP-DEDUCT-101")
                .items(List.of(new VariantQuantityItem(10L, 20))) // Muốn mua 20 trong khi chỉ có 15
                .build();

        when(inventoryMovementRepository.existsByOperationKey("OP-DEDUCT-101")).thenReturn(false);
        when(productVariantRepository.findAllByIdInOrderByIdAscForUpdate(List.of(10L)))
                .thenReturn(List.of(sampleVariant));

        assertThatThrownBy(() -> inventoryService.deductStock(request))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessageContaining("không đủ tồn kho");

        // Đảm bảo số lượng tồn không bị thay đổi
        assertThat(sampleVariant.getStockQuantity()).isEqualTo(15);
        verify(productVariantRepository, never()).save(any());
    }

    @Test
    @DisplayName("T02: Trừ tồn kho có tính idempotent - bỏ qua nếu operationKey đã tồn tại")
    void deductStock_Idempotent_SkipIfExecuted() {
        StockDeductRequest request = StockDeductRequest.builder()
                .orderId(102L)
                .operationKey("OP-DEDUCT-DUPLICATE")
                .items(List.of(new VariantQuantityItem(10L, 1)))
                .build();

        when(inventoryMovementRepository.existsByOperationKey("OP-DEDUCT-DUPLICATE")).thenReturn(true);

        inventoryService.deductStock(request);

        verify(productVariantRepository, never()).findAllByIdInOrderByIdAscForUpdate(any());
        verify(productVariantRepository, never()).save(any());
    }

    @Test
    @DisplayName("T02: Hoàn tồn kho thành công khi hủy đơn hàng")
    void restoreStock_Success() {
        StockRestoreRequest request = StockRestoreRequest.builder()
                .orderId(100L)
                .orderCode("ORD-20261021-001")
                .operationKey("OP-RESTORE-100")
                .reason("Khách hủy đơn")
                .items(List.of(new VariantQuantityItem(10L, 2)))
                .build();

        when(inventoryMovementRepository.existsByOperationKey("OP-RESTORE-100")).thenReturn(false);
        when(productVariantRepository.findAllByIdInOrderByIdAscForUpdate(List.of(10L)))
                .thenReturn(List.of(sampleVariant));

        inventoryService.restoreStock(request);

        assertThat(sampleVariant.getStockQuantity()).isEqualTo(17);
        verify(productVariantRepository, times(1)).save(sampleVariant);
        verify(inventoryMovementRepository, times(1)).save(any(InventoryMovement.class));
    }

    @Test
    @DisplayName("T01: Điều chỉnh số lượng tồn kho thủ công ghi nhận delta chính xác")
    void adjustStock_Success() {
        StockAdjustmentRequest request = StockAdjustmentRequest.builder()
                .variantId(10L)
                .newQuantity(25) // Tăng từ 15 lên 25 (delta = +10)
                .reason("Kiểm kê thực tế cuối tháng")
                .operationKey("OP-ADJUST-10")
                .build();

        when(productVariantRepository.findById(10L)).thenReturn(Optional.of(sampleVariant));
        when(productVariantRepository.save(any(ProductVariant.class))).thenAnswer(i -> i.getArgument(0));

        VariantStockResponse response = inventoryService.adjustStock(request, "1");

        assertThat(response.getStockQuantity()).isEqualTo(25);
        verify(inventoryMovementRepository, times(1)).save(argThat(m ->
                m.getDeltaQuantity() == 10 && m.getReason().equals("Kiểm kê thực tế cuối tháng")
        ));
    }
}
