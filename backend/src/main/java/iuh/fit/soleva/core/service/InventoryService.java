package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.*;
import iuh.fit.soleva.core.entity.InventoryMovement;
import iuh.fit.soleva.core.entity.ProductVariant;
import iuh.fit.soleva.core.repository.*;
import iuh.fit.soleva.infrastructure.mapper.InventoryMapper;
import iuh.fit.soleva.presentation.exception.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import java.util.regex.Pattern;

@Service @RequiredArgsConstructor
public class InventoryService {
    private final ProductVariantRepository productVariantRepository;
    private final InventoryMovementRepository inventoryMovementRepository;
    private final InventoryMapper inventoryMapper;

    @Transactional(propagation=org.springframework.transaction.annotation.Propagation.MANDATORY)
    public void initializeStock(Long id,int quantity) {
        if(quantity<0) throw new VariantException(400,"INVALID_STOCK","Tồn đầu không được âm.");
        var variant=locked(List.of(id)).getFirst();
        if(variant.isStockInitialized()) throw VariantException.conflict("STOCK_ALREADY_INITIALIZED","Tồn đầu đã được khởi tạo.");
        variant.setStockQuantity(quantity); variant.setStockInitialized(true);
        if(quantity>0) inventoryMovementRepository.save(InventoryMovement.builder().variantId(id).deltaQuantity(quantity)
            .reason("INITIAL").operationKey("initial-"+id).build());
    }
    public int availableQuantity(ProductVariant v) { return v.isStockInitialized() ? v.getStockQuantity() : 0; }
    private List<ProductVariant> locked(List<Long> ids) {
        var variants=productVariantRepository.findAllByIdInOrderByIdAscForUpdate(ids);
        if(variants.size()!=ids.size()) throw new ResourceNotFoundException("Không tìm thấy đủ biến thể.");
        return variants;
    }
    private static void key(String key) {
        if(key==null || !key.matches("[A-Za-z0-9_-]{8,100}")) throw new VariantException(400,"INVALID_OPERATION_KEY","Khóa thao tác cần 8–100 ký tự chữ/số/_/-.");
    }
    @Transactional(readOnly=true) public VariantStockResponse getVariantStock(Long id) {
        return inventoryMapper.toVariantStockResponse(productVariantRepository.findById(id)
            .orElseThrow(()->new ResourceNotFoundException("Không tìm thấy biến thể.")));
    }
    @Transactional(readOnly=true) public List<VariantStockResponse> getProductVariantsStock(Long id) {
        return productVariantRepository.findByProductId(id).stream().map(inventoryMapper::toVariantStockResponse).toList();
    }
    @Transactional(readOnly=true) public StockCheckResult checkAvailability(StockCheckRequest request) {
        var details=new ArrayList<StockCheckResult.VariantAvailabilityDetail>();
        for(var item:request.getItems()) {
            var v=productVariantRepository.findById(item.getVariantId()).orElse(null);
            int stock=v==null?0:availableQuantity(v);
            details.add(StockCheckResult.VariantAvailabilityDetail.builder().variantId(item.getVariantId()).sku(v==null?"UNKNOWN":v.getSku())
                .requestedQuantity(item.getQuantity()).availableStock(stock).inStock(v!=null && v.isActive() && stock>=item.getQuantity()).build());
        }
        return StockCheckResult.builder().available(details.stream().allMatch(StockCheckResult.VariantAvailabilityDetail::isInStock)).details(details).build();
    }
    @Transactional public void deductStock(StockDeductRequest r) { move(r.getOperationKey(),r.getOrderId(),r.getActorId(),r.getItems(),-1); }
    @Transactional public void restoreStock(StockRestoreRequest r) { move(r.getOperationKey(),r.getOrderId(),r.getActorId(),r.getItems(),1); }
    private void move(String operation,Long order,Long actor,List<VariantQuantityItem> items,int sign) {
        key(operation);
        var quantities=new TreeMap<Long,Integer>();
        for(var i:items) {
            if(i.getQuantity()==null || i.getQuantity()<=0) throw new VariantException(400,"INVALID_QUANTITY","Số lượng phải lớn hơn 0.");
            quantities.merge(i.getVariantId(),i.getQuantity(),Math::addExact);
        }
        var variants=locked(new ArrayList<>(quantities.keySet()));
        var suffixPattern=Pattern.compile("^"+Pattern.quote(operation)+"-V\\d+$");
        var prior=new ArrayList<>(inventoryMovementRepository.findByOperationKeyStartingWith(operation+"-V")
            .stream().filter(m->suffixPattern.matcher(m.getOperationKey()).matches()).toList());
        inventoryMovementRepository.findByOperationKey(operation).ifPresent(prior::add);
        String reason=sign<0?"ORDER_PLACED":"ORDER_CANCELLED";
        if(!prior.isEmpty()) {
            if(prior.size()!=quantities.size() || prior.stream().anyMatch(m->!Objects.equals(order,m.getOrderId())
                || !reason.equals(m.getReason()) || !quantities.containsKey(m.getVariantId()) || m.getDeltaQuantity()!=sign*quantities.get(m.getVariantId())))
                throw VariantException.conflict("OPERATION_KEY_REUSED","Khóa thao tác đã dùng cho nội dung khác.");
            return;
        }
        for(int i=0;i<variants.size();i++) {
            var v=variants.get(i); int quantity=quantities.get(v.getId());
            if(sign<0 && !v.isActive()) throw VariantException.conflict("VARIANT_INACTIVE","Biến thể "+v.getSku()+" đang ngừng bán.");
            if(sign<0 && availableQuantity(v)<quantity) throw new InsufficientStockException(v.getId(),v.getSku(),quantity,availableQuantity(v));
            v.setStockQuantity(Math.addExact(v.getStockQuantity(),sign*quantity));
            productVariantRepository.save(v);
            // Bản ghi đầu giữ khóa gốc: unique key bảo vệ cả payload khác biến thể khi chạy đồng thời.
            inventoryMovementRepository.saveAndFlush(InventoryMovement.builder().variantId(v.getId()).orderId(order).actorId(actor)
                .deltaQuantity(sign*quantity).reason(reason).operationKey(i==0?operation:operation+"-V"+v.getId()).build());
        }
    }
    @Transactional public VariantStockResponse adjustStock(StockAdjustmentRequest r,String operator) {
        key(r.getOperationKey());
        var v=locked(List.of(r.getVariantId())).getFirst();
        var prior=inventoryMovementRepository.findByOperationKey(r.getOperationKey());
        if(prior.isPresent()) {
            var m=prior.get();
            if(!Objects.equals(m.getVariantId(),r.getVariantId()) || !"ADJUSTMENT".equals(m.getReason())
                || !Objects.equals(m.getActorId(),r.getActorId()) || !Objects.equals(r.getNewQuantity(),v.getStockQuantity())
                || r.getExpectedVersion()==null || v.getVersion()!=r.getExpectedVersion()+1)
                throw VariantException.conflict("OPERATION_KEY_REUSED","Thao tác đã thực hiện; tải lại tồn kho trước khi điều chỉnh tiếp.");
            return inventoryMapper.toVariantStockResponse(v);
        }
        if(!Objects.equals(v.getVersion(),r.getExpectedVersion())) throw VariantException.conflict("STALE_VERSION","Tồn kho đã đổi. Hãy tải lại.");
        int quantity=r.getNewQuantity();
        if(quantity<0) throw new VariantException(400,"INVALID_STOCK","Tồn kho không được âm.");
        int delta=quantity-v.getStockQuantity();
        if(delta==0) return inventoryMapper.toVariantStockResponse(v);
        v.setStockQuantity(quantity); v.setStockInitialized(true);
        productVariantRepository.saveAndFlush(v);
        inventoryMovementRepository.saveAndFlush(InventoryMovement.builder().variantId(v.getId()).deltaQuantity(delta)
            .operationKey(r.getOperationKey()).reason("ADJUSTMENT").actorId(r.getActorId()).build());
        return inventoryMapper.toVariantStockResponse(v);
    }
    @Transactional(readOnly=true) public List<InventoryMovementResponse> getMovementHistory(Long id) {
        return inventoryMovementRepository.findByVariantIdOrderByOccurredAtDesc(id).stream().map(inventoryMapper::toMovementResponse).toList();
    }
}
