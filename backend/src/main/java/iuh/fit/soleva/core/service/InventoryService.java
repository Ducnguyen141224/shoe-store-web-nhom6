package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.entity.ProductVariant;
import iuh.fit.soleva.core.repository.VariantRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Contract tối thiểu để Thành mở rộng service kho. Catalog không trực tiếp ghi stock. */
@Service
@RequiredArgsConstructor
public class InventoryService {
    private final VariantRepository variants;

    @Transactional(propagation = Propagation.MANDATORY)
    public void initializeStock(Long variantId, int quantity) {
        if (quantity < 0) throw new VariantException(400, "INVALID_STOCK", "Tồn đầu phải là số nguyên không âm.");
        var variant = variants.findByIdForUpdate(variantId).orElseThrow(() -> VariantException.missing("biến thể"));
        if (variant.isStockInitialized()) {
            throw VariantException.conflict("STOCK_ALREADY_INITIALIZED", "Tồn đầu đã được khởi tạo; điều chỉnh tiếp theo phải qua service kho.");
        }
        variant.setStockQuantity(quantity);
        variant.setStockInitialized(true);
    }

    public int availableQuantity(ProductVariant variant) {
        return variant.isStockInitialized() ? variant.getStockQuantity() : 0;
    }
}
