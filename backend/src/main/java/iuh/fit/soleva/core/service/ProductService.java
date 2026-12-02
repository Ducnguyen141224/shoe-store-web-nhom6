package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.*;
import iuh.fit.soleva.core.entity.Product;
import iuh.fit.soleva.core.entity.Product.LifecycleStatus;
import iuh.fit.soleva.core.repository.CategoryRepository;
import iuh.fit.soleva.core.repository.ProductRelationRepository;
import iuh.fit.soleva.core.repository.ProductRepository;
import iuh.fit.soleva.core.repository.ProductSpecifications;
import iuh.fit.soleva.infrastructure.mapper.ProductMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Objects;

import static iuh.fit.soleva.core.service.ProductException.Reason.*;

@Service
@RequiredArgsConstructor
@Transactional
public class ProductService {

    private final ProductRepository repository;
    private final CategoryRepository categories;
    private final ProductRelationRepository relations;
    private final ProductMapper mapper;
    private final AssistantCatalogSyncService catalogSync;

    @Transactional(readOnly = true)
    public PageResponse<ProductResponse> search(String query, Long categoryId, LifecycleStatus status,
                                               boolean admin, int page, int size) {
        return search(new ProductSearchRequest(query, categoryId, null, null, null, null,
                null, null, null, status, "id-asc", page, size, null), admin);
    }

    @Transactional(readOnly = true)
    public PageResponse<ProductResponse> search(ProductSearchRequest filter, boolean admin) {
        if (filter.minPrice() != null && filter.maxPrice() != null && filter.minPrice().compareTo(filter.maxPrice()) > 0) {
            throw new ProductException(INVALID_FILTER, "minPrice phải nhỏ hơn hoặc bằng maxPrice.");
        }
        if (filter.categoryId() != null && filter.categoryIds() != null && !filter.categoryIds().isEmpty()) {
            throw new ProductException(INVALID_FILTER, "Chỉ gửi categoryId hoặc categoryIds, không gửi cả hai.");
        }
        if (!admin && filter.lifecycleStatus() != null) throw new ProductException(INVALID_FILTER, "Bộ lọc trạng thái chỉ dành cho Admin.");
        int page = filter.page() == null ? 0 : filter.page();
        int size = filter.size() == null ? 20 : filter.size();
        if (page < 0 || size < 1 || size > 100) throw new ProductException(INVALID_FILTER, "Phân trang không hợp lệ.");
        String sortName = filter.sort() == null || filter.sort().isBlank() ? "id-asc" : filter.sort();
        Sort sort = switch (sortName) {
            case "id-asc" -> Sort.by("id");
            case "id-desc" -> Sort.by(Sort.Direction.DESC, "id");
            case "newest" -> Sort.by(Sort.Order.desc("publishedAt"), Sort.Order.desc("id"));
            case "name" -> Sort.by("name", "id");
            case "price-asc" -> Sort.by("price", "id");
            case "price-desc" -> Sort.by(Sort.Order.desc("price"), Sort.Order.asc("id"));
            default -> throw new ProductException(INVALID_FILTER, "sort không hợp lệ.");
        };
        // Public price ordering comes from the promotion-aware expression in the specification.
        if (!admin && ("price-asc".equals(sortName) || "price-desc".equals(sortName))) sort = Sort.unsorted();
        var result = repository.findAll(ProductSpecifications.search(filter, admin), PageRequest.of(page, size, sort));
        return new PageResponse<>(result.getContent().stream().map(p -> admin ? mapper.toResponse(p) : mapper.toStorefront(p)).toList(),
                result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
    }

    @Transactional(readOnly = true)
    public ProductResponse getById(Long id, boolean admin) {
        Product product = repository.findById(id).orElseThrow(this::notFound);
        if (!admin) requireVisible(product);
        return admin ? mapper.toResponse(product) : mapper.toStorefront(product);
    }

    @Transactional(readOnly = true)
    public ProductResponse getBySlug(String slug) {
        Product product = repository.findBySlugIgnoreCase(slug).orElseThrow(this::notFound);
        requireVisible(product);
        return mapper.toStorefront(product);
    }

    public ProductResponse create(ProductRequest request) {
        var product = new Product();
        applyRequest(product, request);
        // Mọi sản phẩm mới đều là DRAFT, kể cả đã điền đầy đủ thông tin.
        var saved=repository.saveAndFlush(product);
        catalogSync.changed(saved.getId());
        return mapper.toResponse(saved);
    }

    public ProductResponse update(Long id, ProductRequest request) {
        Product product = findForUpdate(id);
        requireVersion(product, request.version());
        var previous=content(product);
        applyRequest(product, request);
        if (product.getLifecycleStatus() == LifecycleStatus.ACTIVE) validatePublish(product);
        var saved=repository.saveAndFlush(product);
        if (!previous.equals(content(saved))) catalogSync.changed(id);
        return mapper.toResponse(saved);
    }

    public ProductResponse publish(Long id, long version) {
        Product product = findForUpdate(id);
        requireVersion(product, version);
        validatePublish(product);
        product.setLifecycleStatus(LifecycleStatus.ACTIVE);
        if (product.getPublishedAt() == null) product.setPublishedAt(Instant.now());
        var saved=repository.saveAndFlush(product);
        catalogSync.changed(id);
        return mapper.toResponse(saved);
    }

    public ProductResponse changeStatus(Long id, ProductStatusRequest request) {
        Product product = findForUpdate(id);
        requireVersion(product, request.version());
        if (request.lifecycleStatus() == LifecycleStatus.ACTIVE) {
            throw new ProductException(INVALID_STATUS_TRANSITION, "Dùng API publish để kiểm tra trước khi mở bán.");
        }
        if (request.lifecycleStatus() == LifecycleStatus.DRAFT && product.getPublishedAt() != null) {
            throw new ProductException(INVALID_STATUS_TRANSITION,
                    "Sản phẩm từng xuất bản chỉ có thể ngừng bán hoặc publish lại; không đưa về nháp.");
        }
        product.setLifecycleStatus(request.lifecycleStatus());
        var saved=repository.saveAndFlush(product);
        catalogSync.changed(id);
        return mapper.toResponse(saved);
    }

    public void delete(Long id, long version) {
        Product product = findForUpdate(id);
        requireVersion(product, version);
        if (relations.hasOrderItems(id)) {
            throw new ProductException(PRODUCT_IN_ORDERS,
                    "Sản phẩm đã có trong đơn hàng, kể cả đơn hủy. Hãy chuyển sang INACTIVE.");
        }
        try {
            relations.deleteUnorderedCatalogRows(id);
            repository.delete(product);
            repository.flush();
            catalogSync.changed(id);
        } catch (DataIntegrityViolationException exception) {
            throw new ProductException(PRODUCT_IN_USE,
                    "Sản phẩm hoặc biến thể còn dữ liệu tham chiếu; hãy ngừng bán thay vì xóa.");
        }
    }

    private Product findForUpdate(Long id) {
        return repository.findByIdForUpdate(id).orElseThrow(this::notFound);
    }

    private record Content(String name, String description, String material, Product.Gender gender,
                           Long categoryId, LifecycleStatus status) { }
    private Content content(Product p) {
        return new Content(p.getName(),p.getDescription(),p.getMaterial(),p.getGender(),p.getCategory().getId(),p.getLifecycleStatus());
    }

    private ProductException notFound() {
        return new ProductException(NOT_FOUND, "Không tìm thấy sản phẩm.");
    }

    private void requireVisible(Product product) {
        if (product.getLifecycleStatus() != LifecycleStatus.ACTIVE || !product.getCategory().isActive()) {
            throw notFound();
        }
    }

    private void requireVersion(Product product, Long version) {
        if (version == null) {
            throw new ProductException(VERSION_REQUIRED, "Cần gửi version lấy từ sản phẩm mới nhất.");
        }
        if (version != product.getVersion()) {
            throw new ProductException(STALE_VERSION, "Sản phẩm đã thay đổi. Vui lòng tải lại trước khi sửa.");
        }
    }

    private void applyRequest(Product product, ProductRequest request) {
        String code = request.code().trim().toUpperCase(Locale.ROOT);
        repository.findByCodeIgnoreCase(code).ifPresent(existing -> {
            if (!Objects.equals(existing.getId(), product.getId())) {
                throw new ProductException(DUPLICATE_CODE, "Mã sản phẩm đã tồn tại.");
            }
        });
        String slug = request.slug();
        if (slug == null || slug.isBlank()) {
            slug = product.getSlug();
            if (slug == null || slug.isBlank()) {
                slug = CatalogSlug.generate(request.name(), "san-pham", value -> repository.findBySlugIgnoreCase(value).isPresent());
            }
        } else {
            slug = slug.trim().toLowerCase(Locale.ROOT);
        }
        repository.findBySlugIgnoreCase(slug).ifPresent(existing -> {
            if (!Objects.equals(existing.getId(), product.getId())) {
                throw new ProductException(DUPLICATE_SLUG, "Slug sản phẩm đã tồn tại.");
            }
        });
        if (request.compareAtPrice() != null
                && (request.price() == null || request.compareAtPrice().compareTo(request.price()) <= 0)) {
            throw new ProductException(INVALID_PRICE, "Giá so sánh phải lớn hơn giá bán.");
        }

        product.setCategory(categories.findById(request.categoryId()).orElseThrow(() ->
                new CategoryException(CategoryException.Reason.NOT_FOUND, "Không tìm thấy danh mục.")));
        product.setCode(code);
        product.setName(request.name().trim());
        product.setSlug(slug);
        product.setDescription(trim(request.description()));
        product.setMaterial(trim(request.material()));
        product.setGender(request.gender());
        product.setPrice(request.price());
        product.setCompareAtPrice(request.compareAtPrice());
    }

    private void validatePublish(Product product) {
        var missing = new ArrayList<String>();
        if (!product.getCategory().isActive()) missing.add("category.active");
        if (blank(product.getName())) missing.add("name");
        if (blank(product.getCode())) missing.add("code");
        if (blank(product.getSlug())) missing.add("slug");
        if (blank(product.getDescription())) missing.add("description");
        if (blank(product.getMaterial())) missing.add("material");
        if (product.getGender() == null) missing.add("gender");
        if (product.getPrice() == null || product.getPrice().signum() <= 0) missing.add("price");
        if (!relations.hasActiveVariant(product.getId())) missing.add("variants");
        if (!relations.hasPrimaryImage(product.getId())) missing.add("primaryImage");
        if (!missing.isEmpty()) {
            throw new ProductException(PUBLISH_INCOMPLETE,
                    "Chưa thể mở bán. Cần bổ sung: " + String.join(", ", missing), missing);
        }
    }

    private boolean blank(String value) {
        return value == null || value.isBlank();
    }

    private String trim(String value) {
        return value == null ? null : value.trim();
    }

}
