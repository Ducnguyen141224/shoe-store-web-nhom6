package iuh.fit.soleva;

import iuh.fit.soleva.core.dto.CategoryRequest;
import iuh.fit.soleva.core.entity.Category;
import iuh.fit.soleva.core.repository.CategoryRepository;
import iuh.fit.soleva.core.repository.ProductRepository;
import iuh.fit.soleva.core.service.CategoryException;
import iuh.fit.soleva.core.service.CategoryService;
import iuh.fit.soleva.core.service.AssistantCatalogSyncService;
import iuh.fit.soleva.infrastructure.mapper.CategoryMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CategoryServiceTest {

    @Mock CategoryRepository repository;
    @Mock ProductRepository products;
    @Mock AssistantCatalogSyncService catalogSync;
    CategoryService service;

    @BeforeEach
    void setUp() {
        service = new CategoryService(repository, new CategoryMapper(), products,catalogSync);
    }

    private Category category(boolean active) {
        var category = new Category();
        category.setId(1L);
        category.setCode("RUNNING");
        category.setName("Giày chạy bộ");
        category.setSlug("giay-chay-bo");
        category.setActive(active);
        return category;
    }

    private CategoryRequest request() {
        return new CategoryRequest("running", " Giày chạy bộ ", "giay-chay-bo", " Mô tả ", true);
    }

    @Test
    void createNormalizesCodeAndTrimsText() {
        when(repository.saveAndFlush(any(Category.class))).thenAnswer(invocation -> {
            Category category = invocation.getArgument(0);
            category.setId(1L);
            return category;
        });

        var result = service.create(request());

        assertThat(result.id()).isEqualTo(1L);
        assertThat(result.code()).isEqualTo("RUNNING");
        assertThat(result.name()).isEqualTo("Giày chạy bộ");
        assertThat(result.description()).isEqualTo("Mô tả");
    }

    @Test
    void duplicateCodeIsRejected() {
        when(repository.findByCodeIgnoreCase("RUNNING")).thenReturn(Optional.of(category(true)));

        assertThatThrownBy(() -> service.create(request()))
                .isInstanceOfSatisfying(CategoryException.class,
                        error -> assertThat(error.getReason()).isEqualTo(CategoryException.Reason.DUPLICATE_CODE));
    }

    @Test
    void duplicateSlugIsRejected() {
        when(repository.findBySlugIgnoreCase("giay-chay-bo")).thenReturn(Optional.of(category(true)));

        assertThatThrownBy(() -> service.create(request()))
                .isInstanceOfSatisfying(CategoryException.class,
                        error -> assertThat(error.getReason()).isEqualTo(CategoryException.Reason.DUPLICATE_SLUG));
    }

    @Test
    void updateCanKeepItsOwnCodeAndSlug() {
        var category = category(true);
        when(repository.findById(1L)).thenReturn(Optional.of(category));
        when(repository.findByCodeIgnoreCase("RUNNING")).thenReturn(Optional.of(category));
        when(repository.findBySlugIgnoreCase("giay-chay-bo")).thenReturn(Optional.of(category));
        when(repository.saveAndFlush(category)).thenReturn(category);

        var result = service.update(1L,
                new CategoryRequest("RUNNING", "Tên mới", "giay-chay-bo", null, false));

        assertThat(result.name()).isEqualTo("Tên mới");
        assertThat(result.active()).isFalse();
    }

    @Test
    void hiddenCategoryCanOnlyBeReadByAdmin() {
        when(repository.findById(1L)).thenReturn(Optional.of(category(false)));

        assertThat(service.getById(1L, true).active()).isFalse();
        assertThatThrownBy(() -> service.getById(1L, false))
                .isInstanceOfSatisfying(CategoryException.class,
                        error -> assertThat(error.getReason()).isEqualTo(CategoryException.Reason.NOT_FOUND));
    }

    @Test
    void missingCategoryIsReportedClearly() {
        assertThatThrownBy(() -> service.getById(99L, true))
                .isInstanceOfSatisfying(CategoryException.class,
                        error -> assertThat(error.getReason()).isEqualTo(CategoryException.Reason.NOT_FOUND));
    }

    @Test
    void foreignKeyViolationPreventsDeletion() {
        when(repository.findById(1L)).thenReturn(Optional.of(category(true)));
        doThrow(new DataIntegrityViolationException("foreign key")).when(repository).flush();

        assertThatThrownBy(() -> service.delete(1L))
                .isInstanceOfSatisfying(CategoryException.class,
                        error -> assertThat(error.getReason()).isEqualTo(CategoryException.Reason.CATEGORY_IN_USE));
    }

    @Test
    void anyProductReferencePreventsDeletionBeforeDatabaseDelete() {
        when(repository.findById(1L)).thenReturn(Optional.of(category(true)));
        when(products.existsByCategoryId(1L)).thenReturn(true);

        assertThatThrownBy(() -> service.delete(1L))
                .isInstanceOfSatisfying(CategoryException.class,
                        error -> assertThat(error.getReason()).isEqualTo(CategoryException.Reason.CATEGORY_IN_USE));
        verify(repository, never()).delete(any(Category.class));
    }
}
