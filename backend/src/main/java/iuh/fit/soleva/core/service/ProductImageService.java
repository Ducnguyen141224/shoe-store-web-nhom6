package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.ProductImageDtos.*;
import iuh.fit.soleva.core.entity.*;
import iuh.fit.soleva.core.repository.*;
import iuh.fit.soleva.infrastructure.storage.CatalogImageStorage;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.*;
import org.springframework.web.multipart.MultipartFile;
import java.util.*;

@Service @RequiredArgsConstructor @Transactional
public class ProductImageService {
    private final ProductRepository products;
    private final ProductImageRepository images;
    private final ColorRepository colors;
    private final CatalogImageStorage storage;

    @Transactional(readOnly = true)
    public ImageResult list(Long productId) {
        Product product = products.findById(productId).orElseThrow(this::missingProduct);
        return result(product);
    }

    public ImageResult upload(Long productId, long productVersion, Long colorId, String altText, MultipartFile file) {
        Product product = lock(productId);
        if (productVersion != product.getVersion()) throw stale();
        if (altText == null || altText.length() > 200) throw new CatalogException(400, "INVALID_ALT_TEXT", "Mô tả ảnh tối đa 200 ký tự.");
        List<ProductImage> gallery = images.findByProductIdOrderByPositionAscIdAsc(productId);
        if (gallery.size() >= 30) throw new CatalogException(409, "GALLERY_FULL", "Mỗi sản phẩm tối đa 30 ảnh.");
        Color color = colorId == null ? null : colors.findById(colorId)
                .filter(Color::isActive).orElseThrow(() -> new CatalogException(400, "INVALID_IMAGE_COLOR", "Màu ảnh không hợp lệ hoặc đang ẩn."));
        var saved = storage.store(file);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) storage.discardNewUpload(saved.key());
            }
        });
        var image = new ProductImage();
        image.setProduct(product);
        image.setColor(color);
        image.setStorageKey(saved.key());
        image.setContentType(saved.contentType());
        image.setByteSize(saved.byteSize());
        image.setWidth(saved.width());
        image.setHeight(saved.height());
        image.setAltText(altText.trim());
        image.setPosition(gallery.stream().mapToInt(ProductImage::getPosition).max().orElse(-1) + 1);
        image.setPrimaryImage(gallery.isEmpty());
        images.saveAndFlush(image);
        touch(product);
        return result(product);
    }

    public ImageResult update(Long id, ImagePatch patch) {
        Product product = lock(images.findProductId(id).orElseThrow(this::missingImage));
        ProductImage image = images.findById(id).orElseThrow(this::missingImage);
        if (image.getVersion() != patch.version()) throw stale();
        if (!patch.primaryImage() && image.isPrimaryImage()) {
            throw new CatalogException(409, "PRIMARY_IMAGE_REQUIRED", "Chọn ảnh khác làm ảnh chính trước.");
        }
        if (patch.primaryImage() && !image.isPrimaryImage()) {
            var gallery = images.findByProductIdOrderByPositionAscIdAsc(product.getId());
            gallery.stream().filter(ProductImage::isPrimaryImage).forEach(i -> i.setPrimaryImage(false));
            images.flush(); // Giải phóng unique key ảnh chính trước khi gán ảnh mới.
            image.setPrimaryImage(true);
        }
        image.setAltText(patch.altText().trim());
        image.setPosition(patch.position());
        images.flush();
        touch(product);
        return result(product);
    }

    public ImageResult delete(Long id, long version) {
        Product product = lock(images.findProductId(id).orElseThrow(this::missingImage));
        var gallery = images.findByProductIdOrderByPositionAscIdAsc(product.getId());
        ProductImage image = gallery.stream().filter(i -> i.getId().equals(id)).findFirst().orElseThrow(this::missingImage);
        if (image.getVersion() != version) throw stale();
        if (gallery.size() == 1 && product.getLifecycleStatus() == Product.LifecycleStatus.ACTIVE) {
            throw new CatalogException(409, "LAST_PRODUCT_IMAGE", "Không thể xóa ảnh cuối của sản phẩm ACTIVE.");
        }
        boolean wasPrimary = image.isPrimaryImage();
        images.delete(image);
        images.flush();
        if (wasPrimary) gallery.stream().filter(i -> !i.getId().equals(id)).findFirst().ifPresent(i -> i.setPrimaryImage(true));
        images.flush();
        touch(product);
        // Không xóa file: URL đã chụp vào đơn hàng vẫn phải xem được.
        return result(product);
    }

    @Transactional(readOnly = true)
    public List<ImageView> gallery(Long productId) {
        return images.findByProductIdOrderByPositionAscIdAsc(productId).stream().map(this::view).toList();
    }

    private ImageResult result(Product product) { return new ImageResult(product.getId(), product.getVersion(), gallery(product.getId())); }
    private ImageView view(ProductImage i) {
        return new ImageView(i.getId(), i.getVersion(), i.getColor() == null ? null : i.getColor().getId(),
                "LOCAL_SPRITE".equals(i.getMediaKind()) ? null : "/api/v1/media/" + i.getStorageKey(), i.getContentType(), i.getByteSize(), i.getWidth(), i.getHeight(),
                i.getAltText(), i.getPosition(), i.isPrimaryImage(),i.getMediaKind(),i.getSpriteIndex());
    }
    private Product lock(Long id) { return products.findByIdForUpdate(id).orElseThrow(this::missingProduct); }
    private void touch(Product p) { p.setCatalogRevision(p.getCatalogRevision() + 1); products.flush(); }
    private CatalogException stale() { return new CatalogException(409, "STALE_VERSION", "Dữ liệu đã thay đổi; tải lại version."); }
    private CatalogException missingImage() { return new CatalogException(404, "IMAGE_NOT_FOUND", "Không tìm thấy ảnh."); }
    private ProductException missingProduct() { return new ProductException(ProductException.Reason.NOT_FOUND, "Không tìm thấy sản phẩm."); }
}
