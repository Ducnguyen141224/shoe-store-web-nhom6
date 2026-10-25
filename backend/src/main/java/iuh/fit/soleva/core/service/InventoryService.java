package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.*;
import iuh.fit.soleva.core.entity.InventoryMovement;
import iuh.fit.soleva.core.entity.ProductVariant;
import iuh.fit.soleva.core.repository.InventoryMovementRepository;
import iuh.fit.soleva.core.repository.ProductVariantRepository;
import iuh.fit.soleva.infrastructure.mapper.InventoryMapper;
import iuh.fit.soleva.presentation.exception.InsufficientStockException;
import iuh.fit.soleva.presentation.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class InventoryService {
    @Transactional(propagation=org.springframework.transaction.annotation.Propagation.MANDATORY)
    public void initializeStock(Long id,int quantity) {
        if(quantity<0) throw new VariantException(400,"INVALID_STOCK","Tồn đầu không được âm.");
        var variant=productVariantRepository.findAllByIdInOrderByIdAscForUpdate(List.of(id)).stream().findFirst()
            .orElseThrow(()->VariantException.missing("biến thể"));
        if(variant.isStockInitialized()) throw VariantException.conflict("STOCK_ALREADY_INITIALIZED","Tồn đầu đã được khởi tạo.");
        variant.setStockQuantity(quantity); variant.setStockInitialized(true);
        if(quantity>0) inventoryMovementRepository.save(InventoryMovement.builder().variantId(id).deltaQuantity(quantity)
            .reason("INITIAL").operationKey("initial-"+id).build());
    }
    public int availableQuantity(ProductVariant variant) { return variant.isStockInitialized()?variant.getStockQuantity():0; }

    private final ProductVariantRepository productVariantRepository;
    private final InventoryMovementRepository inventoryMovementRepository;
    private final InventoryMapper inventoryMapper;

    @Transactional(readOnly = true)
    public VariantStockResponse getVariantStock(Long variantId) {
        ProductVariant variant = productVariantRepository.findById(variantId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy biến thể với ID: " + variantId));
        return inventoryMapper.toVariantStockResponse(variant);
    }

    @Transactional(readOnly = true)
    public List<VariantStockResponse> getProductVariantsStock(Long productId) {
        return productVariantRepository.findByProductId(productId).stream()
                .map(inventoryMapper::toVariantStockResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public StockCheckResult checkAvailability(StockCheckRequest request) {
        List<StockCheckResult.VariantAvailabilityDetail> details = new ArrayList<>();
        boolean allInStock = true;

        for (VariantQuantityItem item : request.getItems()) {
            Optional<ProductVariant> opt = productVariantRepository.findById(item.getVariantId());
            if (opt.isEmpty()) {
                allInStock = false;
                details.add(StockCheckResult.VariantAvailabilityDetail.builder()
                        .variantId(item.getVariantId())
                        .sku("UNKNOWN")
                        .requestedQuantity(item.getQuantity())
                        .availableStock(0)
                        .inStock(false)
                        .build());
            } else {
                ProductVariant variant = opt.get();
                boolean enough = variant.getStockQuantity() >= item.getQuantity();
                if (!enough) {
                    allInStock = false;
                }
                details.add(StockCheckResult.VariantAvailabilityDetail.builder()
                        .variantId(variant.getId())
                        .sku(variant.getSku())
                        .requestedQuantity(item.getQuantity())
                        .availableStock(variant.getStockQuantity())
                        .inStock(enough)
                        .build());
            }
        }

        return StockCheckResult.builder()
                .available(allInStock)
                .details(details)
                .build();
    }

    /**
     * Trừ kho trong transaction tạo đơn hàng (T02).
     * 1. Kiểm tra idempotency qua operationKey - nếu đã trừ rồi thì bỏ qua chống duplicate.
     * 2. Gom nhóm và sắp xếp variantId tăng dần để khóa hàng (PESSIMISTIC_WRITE) có thứ tự,
     *    loại trừ triệt để nguy cơ deadlock khi nhiều đơn mua đồng thời.
     * 3. Kiểm tra số lượng tồn khả dụng, nếu thiếu lập tức quăng InsufficientStockException để rollback.
     * 4. Ghi nhận InventoryMovement với delta_quantity âm.
     */
    @Transactional
    public void deductStock(StockDeductRequest request) {
        if (inventoryMovementRepository.existsByOperationKey(request.getOperationKey())) {
            log.warn("Thao tác trừ kho với operationKey [{}] đã được thực hiện trước đó. Bỏ qua chống lặp.",
                    request.getOperationKey());
            return;
        }

        // Gom nhóm số lượng theo variantId
        Map<Long, Integer> quantityByVariant = new HashMap<>();
        for (VariantQuantityItem item : request.getItems()) {
            quantityByVariant.merge(item.getVariantId(), item.getQuantity(), Integer::sum);
        }

        // Sắp xếp variantId tăng dần để khóa xác định thứ tự, chống Deadlock
        List<Long> sortedVariantIds = quantityByVariant.keySet().stream()
                .sorted()
                .collect(Collectors.toList());

        List<ProductVariant> lockedVariants = productVariantRepository.findAllByIdInOrderByIdAscForUpdate(sortedVariantIds);
        Map<Long, ProductVariant> variantMap = lockedVariants.stream()
                .collect(Collectors.toMap(ProductVariant::getId, v -> v));

        // Kiểm tra tính đầy đủ và số lượng tồn khả dụng
        for (Map.Entry<Long, Integer> entry : quantityByVariant.entrySet()) {
            Long variantId = entry.getKey();
            Integer reqQty = entry.getValue();

            ProductVariant variant = variantMap.get(variantId);
            if (variant == null) {
                throw new ResourceNotFoundException("Không tìm thấy biến thể với ID: " + variantId);
            }

            if (variant.getStockQuantity() < reqQty) {
                log.error("Hết hàng khi trừ kho: SKU [{}], cần [{}], còn [{}]",
                        variant.getSku(), reqQty, variant.getStockQuantity());
                throw new InsufficientStockException(variantId, variant.getSku(), reqQty, variant.getStockQuantity());
            }
        }

        // Thực hiện trừ kho và ghi vết
        for (Map.Entry<Long, Integer> entry : quantityByVariant.entrySet()) {
            Long variantId = entry.getKey();
            Integer reqQty = entry.getValue();
            ProductVariant variant = variantMap.get(variantId);

            int previousStock = variant.getStockQuantity();
            int newStock = previousStock - reqQty;
            variant.setStockQuantity(newStock);
            productVariantRepository.save(variant);

            String itemOpKey = request.getOperationKey() + "-V" + variantId;
            InventoryMovement movement = InventoryMovement.builder()
                    .variantId(variantId)
                    .orderId(request.getOrderId())
                    .deltaQuantity(-reqQty)
                    .operationKey(itemOpKey)
                    .reason("ORDER_PLACED")
                    .actorId(request.getActorId())
                    .build();
            inventoryMovementRepository.save(movement);
        }

        log.info("Trừ kho thành công cho đơn hàng [{}], tổng biến thể: {}",
                request.getOrderId(), quantityByVariant.size());
    }

    /**
     * Hoàn trả tồn kho khi đơn hàng bị hủy (T02/T05).
     * Đảm bảo tính idempotent: không hoàn kho hai lần cho cùng một sự kiện hủy.
     */
    @Transactional
    public void restoreStock(StockRestoreRequest request) {
        if (inventoryMovementRepository.existsByOperationKey(request.getOperationKey())) {
            log.warn("Thao tác hoàn kho với operationKey [{}] đã được thực hiện trước đó. Bỏ qua.",
                    request.getOperationKey());
            return;
        }

        Map<Long, Integer> quantityByVariant = new HashMap<>();
        for (VariantQuantityItem item : request.getItems()) {
            quantityByVariant.merge(item.getVariantId(), item.getQuantity(), Integer::sum);
        }

        List<Long> sortedVariantIds = quantityByVariant.keySet().stream()
                .sorted()
                .collect(Collectors.toList());

        List<ProductVariant> lockedVariants = productVariantRepository.findAllByIdInOrderByIdAscForUpdate(sortedVariantIds);
        Map<Long, ProductVariant> variantMap = lockedVariants.stream()
                .collect(Collectors.toMap(ProductVariant::getId, v -> v));

        for (Map.Entry<Long, Integer> entry : quantityByVariant.entrySet()) {
            Long variantId = entry.getKey();
            Integer restoreQty = entry.getValue();
            ProductVariant variant = variantMap.get(variantId);

            if (variant == null) {
                log.warn("Không tìm thấy biến thể [{}] khi hoàn kho cho đơn [{}]", variantId, request.getOrderId());
                continue;
            }

            int previousStock = variant.getStockQuantity();
            int newStock = previousStock + restoreQty;
            variant.setStockQuantity(newStock);
            productVariantRepository.save(variant);

            String itemOpKey = request.getOperationKey() + "-V" + variantId;
            InventoryMovement movement = InventoryMovement.builder()
                    .variantId(variantId)
                    .orderId(request.getOrderId())
                    .deltaQuantity(restoreQty)
                    .operationKey(itemOpKey)
                    .reason("ORDER_CANCELLED")
                    .actorId(request.getActorId())
                    .build();
            inventoryMovementRepository.save(movement);
        }

        log.info("Hoàn tồn kho thành công cho đơn hàng [{}]", request.getOrderId());
    }

    /**
     * Quản trị viên điều chỉnh tồn kho thủ công (T01).
     */
    @Transactional
    public VariantStockResponse adjustStock(StockAdjustmentRequest request, String operator) {
        ProductVariant variant = productVariantRepository.findById(request.getVariantId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy biến thể với ID: " + request.getVariantId()));

        int previousStock = variant.getStockQuantity();
        int newStock = request.getNewQuantity();
        int delta = newStock - previousStock;

        variant.setStockQuantity(newStock);
        ProductVariant saved = productVariantRepository.save(variant);

        String opKey = request.getOperationKey() != null
                ? request.getOperationKey()
                : "MANUAL-" + variant.getId() + "-" + System.currentTimeMillis();

        Long actorId = request.getActorId();
        if (actorId == null && operator != null) {
            try {
                actorId = Long.valueOf(operator);
            } catch (NumberFormatException ignored) {}
        }

        InventoryMovement movement = InventoryMovement.builder()
                .variantId(variant.getId())
                .deltaQuantity(delta)
                .operationKey(opKey)
                .reason("ADJUSTMENT")
                .actorId(actorId)
                .build();
        inventoryMovementRepository.save(movement);

        log.info("Điều chỉnh tồn kho biến thể [{}] từ [{}] sang [{}] bởi actor [{}]",
                variant.getSku(), previousStock, newStock, actorId);
        return inventoryMapper.toVariantStockResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<InventoryMovementResponse> getMovementHistory(Long variantId) {
        return inventoryMovementRepository.findByVariantIdOrderByOccurredAtDesc(variantId).stream()
                .map(inventoryMapper::toMovementResponse)
                .collect(Collectors.toList());
    }
}
