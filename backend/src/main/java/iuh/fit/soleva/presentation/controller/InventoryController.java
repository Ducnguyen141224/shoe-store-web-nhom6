package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.dto.*;
import iuh.fit.soleva.core.service.InventoryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/inventory")
@RequiredArgsConstructor
@CrossOrigin(origins = "*") // Hỗ trợ frontend React dev server
public class InventoryController {

    private final InventoryService inventoryService;

    @GetMapping("/variants/{variantId}")
    public ResponseEntity<VariantStockResponse> getVariantStock(@PathVariable Long variantId) {
        return ResponseEntity.ok(inventoryService.getVariantStock(variantId));
    }

    @GetMapping("/products/{productId}")
    public ResponseEntity<List<VariantStockResponse>> getProductVariantsStock(@PathVariable Long productId) {
        return ResponseEntity.ok(inventoryService.getProductVariantsStock(productId));
    }

    @PostMapping("/check-availability")
    public ResponseEntity<StockCheckResult> checkAvailability(@Valid @RequestBody StockCheckRequest request) {
        return ResponseEntity.ok(inventoryService.checkAvailability(request));
    }

    @PostMapping("/deduct")
    public ResponseEntity<Void> deductStock(@Valid @RequestBody StockDeductRequest request) {
        inventoryService.deductStock(request);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/restore")
    public ResponseEntity<Void> restoreStock(@Valid @RequestBody StockRestoreRequest request) {
        inventoryService.restoreStock(request);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/adjust")
    public ResponseEntity<VariantStockResponse> adjustStock(
            @Valid @RequestBody StockAdjustmentRequest request,
            @RequestHeader(value = "X-Operator-User", required = false, defaultValue = "ADMIN") String operator
    ) {
        return ResponseEntity.ok(inventoryService.adjustStock(request, operator));
    }

    @GetMapping("/movements/{variantId}")
    public ResponseEntity<List<InventoryMovementResponse>> getMovementHistory(@PathVariable Long variantId) {
        return ResponseEntity.ok(inventoryService.getMovementHistory(variantId));
    }
}
