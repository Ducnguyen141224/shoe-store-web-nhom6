package iuh.fit.soleva.core.service;
import iuh.fit.soleva.core.dto.StoreDtos.ProductResponse;
import iuh.fit.soleva.core.entity.Product;
import iuh.fit.soleva.core.repository.*;
import iuh.fit.soleva.core.model.BusinessException;
import iuh.fit.soleva.infrastructure.mapper.StoreMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
/** Wishlist read adapter. Catalog CRUD remains in ProductService. */
@Service @RequiredArgsConstructor @Transactional(readOnly=true)
public class CatalogService {
 private final ProductRepository products;
 private final ProductVariantRepository variants;
 public Product requireProduct(long id) { return products.findById(id).orElseThrow(() -> new BusinessException(404,"PRODUCT_NOT_FOUND","Không tìm thấy sản phẩm.")); }
 public ProductResponse get(long id) { return StoreMapper.product(requireProduct(id),variants.findByProductId(id)); }
 public static void checkVersion(long actual,long expected) { if(actual!=expected) throw new BusinessException(409,"VERSION_CONFLICT","Dữ liệu đã thay đổi, hãy tải lại."); }
}
