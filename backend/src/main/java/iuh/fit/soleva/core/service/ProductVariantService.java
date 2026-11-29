package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.ProductVariantDtos.*;
import iuh.fit.soleva.core.entity.Product;
import iuh.fit.soleva.core.entity.ProductVariant;
import iuh.fit.soleva.core.repository.*;
import iuh.fit.soleva.infrastructure.mapper.VariantMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional
public class ProductVariantService {
    private final ProductRepository products;
    private final VariantRepository variants;
    private final ProductRelationRepository relations;
    private final CatalogAttributeService attributes;
    private final InventoryService inventory;
    private final VariantMapper mapper;
    private final ObjectProvider<AssistantCatalogSyncService> catalogSync;

    @Transactional(readOnly = true)
    public List<VariantView> list(Long productId, boolean admin) {
        Product product = products.findById(productId).orElseThrow(this::missingProduct);
        if (!admin) requireVisible(product);
        return variants.findByProductIdOrderById(productId).stream()
                .filter(v -> admin || mapper.usable(v)).map(v -> mapper.variant(v, admin)).toList();
    }

    @Transactional(readOnly = true)
    public VariantView get(Long id, boolean admin) {
        ProductVariant variant = variants.findById(id).orElseThrow(this::missingVariant);
        if (!admin) {
            requireVisible(variant.getProduct());
            if (!mapper.usable(variant)) throw missingVariant();
        }
        return mapper.variant(variant, admin);
    }

    // Nhựt Nam/Đức dùng variantId để lấy định danh và giá hiện tại; kho vẫn cần khóa/trừ lại khi đặt đơn.
    @Transactional(readOnly = true)
    public VariantView resolvePurchasableVariant(Long variantId) {
        return get(variantId, false);
    }

    public BatchResult createBatch(Long productId, VariantBatch batch) {
        Product product = lockProduct(productId);
        if (batch.productVersion() != product.getVersion()) {
            throw VariantException.conflict("STALE_VERSION", "Sản phẩm đã thay đổi; lấy lại productVersion trước khi thêm biến thể.");
        }
        var combinations = new HashSet<String>();
        var skus = new HashSet<String>();
        var pending = new ArrayList<ProductVariant>();
        for (VariantInput input : batch.variants()) {
            String sku = input.sku().trim().toUpperCase(Locale.ROOT);
            if (!skus.add(sku) || !combinations.add(input.colorId() + ":" + input.sizeId())) {
                throw VariantException.conflict("DUPLICATE_VARIANT", "SKU hoặc tổ hợp màu-size bị trùng trong cùng lô.");
            }
            if (variants.findBySkuIgnoreCase(sku).isPresent()) throw VariantException.conflict("DUPLICATE_SKU", "SKU đã tồn tại: " + sku);
            if (variants.existsByProductIdAndColorIdAndSizeId(productId, input.colorId(), input.sizeId())) {
                throw VariantException.conflict("DUPLICATE_COMBINATION", "Sản phẩm đã có tổ hợp màu-size này; dùng lại variantId hiện có.");
            }
            var color = attributes.color(input.colorId());
            var size = attributes.size(input.sizeId());
            if (!color.isActive() || !size.isActive()) throw new VariantException(400, "INACTIVE_ATTRIBUTE", "Màu và size phải đang hoạt động.");
            var variant = new ProductVariant();
            variant.setProduct(product);
            variant.setColor(color);
            variant.setSize(size);
            variant.setSku(sku);
            variant.setActive(input.active());
            pending.add(variant);
        }
        for (int index = 0; index < pending.size(); index++) {
            ProductVariant saved = variants.saveAndFlush(pending.get(index));
            inventory.initializeStock(saved.getId(), batch.variants().get(index).initialStock());
        }
        touch(product);
        return new BatchResult(productId, product.getVersion(), pending.stream().map(v -> mapper.variant(v, true)).toList());
    }

    public MutationResult update(Long id, VariantPatch input) {
        Product product = lockProduct(variants.findProductId(id).orElseThrow(this::missingVariant));
        ProductVariant variant = variants.findByIdForUpdate(id).orElseThrow(this::missingVariant);
        requireVersion(variant, input.version());
        if (input.details() != null) updateDetails(variant, input.details());
        variant.setActive(input.active());
        variants.flush();
        requireActiveProductStillHasVariant(product);
        touch(product);
        return new MutationResult(product.getId(), product.getVersion(), mapper.variant(variant, true));
    }

    private void updateDetails(ProductVariant variant, VariantDetails input) {
        String sku = input.sku().trim().toUpperCase(Locale.ROOT);
        boolean skuChanged = !sku.equals(variant.getSku());
        boolean combinationChanged = !input.colorId().equals(variant.getColor().getId())
                || !input.sizeId().equals(variant.getSize().getId());
        if (!skuChanged && !combinationChanged) return;

        if (relations.hasVariantOrderItems(variant.getId())) {
            throw VariantException.conflict("VARIANT_IN_ORDERS",
                    "Biến thể đã có trong đơn nên không thể sửa SKU, màu hoặc size.");
        }
        if (skuChanged && variants.findBySkuIgnoreCase(sku)
                .filter(existing -> !existing.getId().equals(variant.getId())).isPresent()) {
            throw VariantException.conflict("DUPLICATE_SKU", "SKU đã tồn tại: " + sku);
        }
        if (combinationChanged) {
            var color = attributes.color(input.colorId());
            var size = attributes.size(input.sizeId());
            if (!color.isActive() || !size.isActive()) {
                throw new VariantException(400, "INACTIVE_ATTRIBUTE", "Màu và size phải đang hoạt động.");
            }
            if (variants.existsByProductIdAndColorIdAndSizeId(variant.getProduct().getId(), color.getId(), size.getId())) {
                throw VariantException.conflict("DUPLICATE_COMBINATION", "Sản phẩm đã có tổ hợp màu-size này.");
            }
            variant.setColor(color);
            variant.setSize(size);
        }
        variant.setSku(sku);
    }

    public void delete(Long id, long version) {
        Product product = lockProduct(variants.findProductId(id).orElseThrow(this::missingVariant));
        ProductVariant variant = variants.findByIdForUpdate(id).orElseThrow(this::missingVariant);
        requireVersion(variant, version);
        if (relations.hasVariantOrderItems(id)) throw VariantException.conflict("VARIANT_IN_ORDERS", "Biến thể đã có trong đơn; hãy ẩn thay vì xóa.");
        try {
            variants.delete(variant);
            variants.flush();
        } catch (DataIntegrityViolationException exception) {
            throw VariantException.conflict("VARIANT_IN_USE", "Biến thể còn dữ liệu tham chiếu; hãy ẩn thay vì xóa.");
        }
        requireActiveProductStillHasVariant(product);
        touch(product);
    }

    private Product lockProduct(Long id) {
        return products.findByIdForUpdate(id).orElseThrow(this::missingProduct);
    }

    private void touch(Product product) {
        product.setCatalogRevision(product.getCatalogRevision() + 1);
        products.flush();
        catalogSync.ifAvailable(sync -> sync.changed(product.getId()));
    }

    private void requireActiveProductStillHasVariant(Product product) {
        if (product.getLifecycleStatus() == Product.LifecycleStatus.ACTIVE && variants.countUsableVariants(product.getId()) == 0) {
            throw VariantException.conflict("LAST_ACTIVE_VARIANT", "Không thể bỏ biến thể hợp lệ cuối của sản phẩm ACTIVE; ngừng bán sản phẩm trước.");
        }
    }

    private void requireVersion(ProductVariant variant, long version) {
        if (variant.getVersion() != version) throw VariantException.conflict("STALE_VERSION", "Biến thể đã thay đổi; vui lòng tải lại.");
    }

    private void requireVisible(Product product) {
        if (product.getLifecycleStatus() != Product.LifecycleStatus.ACTIVE || !product.getCategory().isActive()) throw missingProduct();
    }

    private ProductException missingProduct() {
        return new ProductException(ProductException.Reason.NOT_FOUND, "Không tìm thấy sản phẩm.");
    }

    private VariantException missingVariant() {
        return new VariantException(404, "VARIANT_NOT_FOUND", "Không tìm thấy biến thể.");
    }
}
