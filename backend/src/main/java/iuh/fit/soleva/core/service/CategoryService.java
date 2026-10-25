package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.CategoryRequest;
import iuh.fit.soleva.core.dto.CategoryResponse;
import iuh.fit.soleva.core.dto.PageResponse;
import iuh.fit.soleva.core.entity.Category;
import iuh.fit.soleva.core.repository.CategoryRepository;
import iuh.fit.soleva.core.repository.ProductRepository;
import iuh.fit.soleva.infrastructure.mapper.CategoryMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Objects;

import static iuh.fit.soleva.core.service.CategoryException.Reason.*;

@Service
@RequiredArgsConstructor
@Transactional
public class CategoryService {

    private final CategoryRepository repository;
    private final CategoryMapper mapper;
    private final ProductRepository products;

    @Transactional(readOnly = true)
    public PageResponse<CategoryResponse> search(String query, Boolean active, int page, int size) {
        String keyword = toSearchPattern(query);
        var result = repository.search(keyword, active, PageRequest.of(page, size, Sort.by("id")));

        return new PageResponse<>(
                result.getContent().stream().map(mapper::toResponse).toList(),
                result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public CategoryResponse getById(Long id, boolean admin) {
        Category category = findCategory(id);
        if (!admin && !category.isActive()) {
            throw notFound();
        }
        return mapper.toResponse(category);
    }

    public CategoryResponse create(CategoryRequest request) {
        Category category = new Category();
        applyRequest(category, request);
        return mapper.toResponse(repository.saveAndFlush(category));
    }

    public CategoryResponse update(Long id, CategoryRequest request) {
        Category category = findCategory(id);
        applyRequest(category, request);
        return mapper.toResponse(repository.saveAndFlush(category));
    }

    public CategoryResponse changeStatus(Long id, boolean active) {
        Category category = findCategory(id);
        category.setActive(active);
        return mapper.toResponse(repository.saveAndFlush(category));
    }

    public void delete(Long id) {
        Category category = findCategory(id);
        // Kiểm tra trước, không lọc lifecycleStatus nên sản phẩm ẩn/nháp cũng chặn xóa.
        if (products.existsByCategoryId(id)) {
            throw new CategoryException(CATEGORY_IN_USE,
                    "Danh mục còn sản phẩm tham chiếu, kể cả sản phẩm đang ẩn. Không thể xóa.");
        }
        try {
            repository.delete(category);
            // Kiểm tra khóa ngoại ngay trong transaction, không đợi đến sau khi trả response.
            repository.flush();
        } catch (DataIntegrityViolationException exception) {
            throw new CategoryException(CATEGORY_IN_USE,
                    "Danh mục còn sản phẩm tham chiếu, kể cả sản phẩm đang ẩn. Không thể xóa.");
        }
    }

    private Category findCategory(Long id) {
        return repository.findById(id).orElseThrow(this::notFound);
    }

    private CategoryException notFound() {
        return new CategoryException(NOT_FOUND, "Không tìm thấy danh mục.");
    }

    private void applyRequest(Category category, CategoryRequest request) {
        String code = request.code().trim().toUpperCase(Locale.ROOT);
        String slug = request.slug().trim().toLowerCase(Locale.ROOT);

        repository.findByCodeIgnoreCase(code).ifPresent(existing -> {
            if (!Objects.equals(existing.getId(), category.getId())) {
                throw new CategoryException(DUPLICATE_CODE, "Mã danh mục đã tồn tại.");
            }
        });
        repository.findBySlugIgnoreCase(slug).ifPresent(existing -> {
            if (!Objects.equals(existing.getId(), category.getId())) {
                throw new CategoryException(DUPLICATE_SLUG, "Slug danh mục đã tồn tại.");
            }
        });

        category.setCode(code);
        category.setName(request.name().trim());
        category.setSlug(slug);
        category.setDescription(request.description() == null ? null : request.description().trim());
        category.setActive(request.active());
    }

    private String toSearchPattern(String query) {
        if (query == null || query.isBlank()) {
            return null;
        }
        // Tìm ký tự % và _ theo đúng nội dung nhập, không coi là wildcard của SQL.
        String escaped = query.trim().toLowerCase(Locale.ROOT)
                .replace("!", "!!").replace("%", "!%").replace("_", "!_");
        return "%" + escaped + "%";
    }
}
