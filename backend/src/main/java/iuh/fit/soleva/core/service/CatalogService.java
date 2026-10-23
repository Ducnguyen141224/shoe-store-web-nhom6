package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.StoreDtos.*;
import iuh.fit.soleva.core.entity.*;
import iuh.fit.soleva.core.model.BusinessException;
import iuh.fit.soleva.core.repository.*;
import iuh.fit.soleva.infrastructure.mapper.StoreMapper;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.time.Clock;
import java.util.UUID;

@Service @Transactional(readOnly = true)
public class CatalogService {
    private final ProductRepository products;
    private final ProductVariantRepository variants;
    private final InventoryMovementRepository movements;
    private final Clock clock;
    public CatalogService(ProductRepository products, ProductVariantRepository variants,InventoryMovementRepository movements,Clock clock) {
        this.products = products; this.variants = variants; this.movements=movements; this.clock=clock;
    }
    public List<ProductResponse> list(int page, int size) {
        return products.findAll(PageRequest.of(Math.max(0, page), Math.clamp(size, 1, 100), Sort.by("id")))
                .stream().filter(p -> p.active).map(this::response).toList();
    }
    public ProductResponse get(long id) { return response(requireProduct(id)); }
    public ProductResponse bySlug(String slug) {
        return response(products.findBySlug(slug).orElseThrow(() -> new BusinessException(404, "PRODUCT_NOT_FOUND", "Không tìm thấy sản phẩm")));
    }
    public Product requireProduct(long id) {
        return products.findById(id).orElseThrow(() -> new BusinessException(404, "PRODUCT_NOT_FOUND", "Không tìm thấy sản phẩm"));
    }
    public ProductVariant requireVariant(long id) {
        return variants.findById(id).orElseThrow(() -> new BusinessException(404, "VARIANT_NOT_FOUND", "Không tìm thấy biến thể"));
    }
    @Transactional
    public ProductResponse saveProduct(Long id, ProductRequest request) {
        Product p = id == null ? new Product() : requireProduct(id);
        checkVersion(p.version, request.expectedVersion());
        p.slug=request.slug(); p.name=request.name().trim(); p.price=request.price();
        p.imageUrl=request.imageUrl(); p.active=request.active();
        return response(products.saveAndFlush(p));
    }
    @Transactional
    public VariantResponse saveVariant(Long id, VariantRequest request) {
        ProductVariant v = id == null ? new ProductVariant() : variants.lockById(id)
                .orElseThrow(() -> new BusinessException(404, "VARIANT_NOT_FOUND", "Không tìm thấy biến thể"));
        checkVersion(v.version, request.expectedVersion());
        if (id != null && (!v.product.getId().equals(request.productId()) || !v.color.equals(request.color()) || !v.size.equals(request.size()))) {
            throw new BusinessException(409, "VARIANT_IDENTITY_IMMUTABLE", "Tạo biến thể mới khi đổi sản phẩm, màu hoặc size");
        }
        int previousStock=v.stockQuantity;
        v.product=requireProduct(request.productId()); v.sku=request.sku().trim();
        v.color=request.color().trim(); v.size=request.size().trim(); v.stockQuantity=request.stock(); v.active=request.active();
        variants.saveAndFlush(v);
        if(v.stockQuantity!=previousStock) {
            InventoryMovement movement=new InventoryMovement(); movement.variant=v; movement.delta=v.stockQuantity-previousStock;
            movement.reason=id==null?"INITIAL_STOCK":"ADMIN_ADJUSTMENT"; movement.operationKey="ADMIN-"+UUID.randomUUID();
            movement.occurredAt=clock.instant(); movements.save(movement);
        }
        return StoreMapper.variant(v);
    }
    private ProductResponse response(Product p) { return StoreMapper.product(p, variants.findByProductIdOrderById(p.getId())); }
    public static void checkVersion(long actual, long expected) {
        if(actual != expected) throw new BusinessException(409, "VERSION_CONFLICT", "Dữ liệu đã thay đổi, hãy tải lại");
    }
}
