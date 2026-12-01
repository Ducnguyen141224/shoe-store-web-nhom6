package iuh.fit.soleva;

import iuh.fit.soleva.core.dto.*;
import iuh.fit.soleva.core.entity.Category;
import iuh.fit.soleva.core.entity.Product;
import iuh.fit.soleva.core.repository.*;
import iuh.fit.soleva.core.service.ProductException;
import iuh.fit.soleva.core.service.ProductService;
import iuh.fit.soleva.core.service.AssistantCatalogSyncService;
import iuh.fit.soleva.infrastructure.mapper.CategoryMapper;
import iuh.fit.soleva.infrastructure.mapper.ProductMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import jakarta.validation.Validation;

import static iuh.fit.soleva.core.entity.Product.LifecycleStatus.*;
import static iuh.fit.soleva.core.service.ProductException.Reason.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock ProductRepository repository;
    @Mock CategoryRepository categories;
    @Mock ProductRelationRepository relations;
    @Mock AssistantCatalogSyncService catalogSync;
    ProductService service;

    @BeforeEach
    void setUp() {
        service = new ProductService(repository, categories, relations, new ProductMapper(new CategoryMapper(), mock(iuh.fit.soleva.core.service.PromotionService.class)),catalogSync);
    }

    private Product product() {
        var category = new Category();
        category.setId(1L);
        category.setActive(true);
        var product = new Product();
        product.setId(1L);
        product.setCategory(category);
        product.setCode("SHOE-01");
        product.setName("Giày chạy bộ");
        product.setSlug("shoe-01");
        product.setDescription("Giày chạy bộ nhẹ");
        product.setMaterial("Vải dệt");
        product.setGender(Product.Gender.UNISEX);
        product.setPrice(new BigDecimal("500000"));
        product.setCompareAtPrice(new BigDecimal("600000"));
        return product;
    }

    private ProductRequest request(Long version) {
        return new ProductRequest(1L, "shoe-01", " Giày chạy bộ ", "shoe-01", " Mô tả ",
                " Vải ", Product.Gender.UNISEX, new BigDecimal("500000"), new BigDecimal("600000"), version);
    }

    private void prepareAutomaticSlugCreation() {
        when(categories.findById(1L)).thenReturn(Optional.of(product().getCategory()));
        when(repository.saveAndFlush(any(Product.class))).thenAnswer(call -> {
            Product saved = call.getArgument(0); saved.setId(1L); return saved;
        });
    }

    @Test
    void omittedSlugIsGeneratedFromVietnameseProductName() {
        prepareAutomaticSlugCreation();
        var result = service.create(new ProductRequest(1L, "SHOE-NEW", "Giày Đế Bằng – Nữ", null, null, null, null, null, null, null));
        assertThat(result.slug()).isEqualTo("giay-de-bang-nu");
    }

    @Test
    void generatedProductSlugRemainsUniqueAndWithinLimitForLongNames() {
        prepareAutomaticSlugCreation();
        String base = "a".repeat(180);
        when(repository.findBySlugIgnoreCase(base)).thenReturn(Optional.of(product()));
        var result = service.create(new ProductRequest(1L, "SHOE-NEW", "a".repeat(200), null, null, null, null, null, null, null));
        assertThat(result.slug()).isEqualTo("a".repeat(178) + "-2").hasSize(180);
    }

    @Test
    void generatedProductSlugHasFallbackForNonLatinNames() {
        prepareAutomaticSlugCreation();
        var result = service.create(new ProductRequest(1L, "SHOE-NEW", "鞋 👟", "", null, null, null, null, null, null));
        assertThat(result.slug()).isEqualTo("san-pham");
    }

    @Test
    void renameWithoutSlugKeepsExistingProductLink() {
        var product = product();
        product.setSlug("legacy-running-link");
        when(repository.findByIdForUpdate(1L)).thenReturn(Optional.of(product));
        when(repository.findBySlugIgnoreCase(product.getSlug())).thenReturn(Optional.of(product));
        when(categories.findById(1L)).thenReturn(Optional.of(product.getCategory()));
        when(repository.saveAndFlush(product)).thenReturn(product);
        var result = service.update(1L, new ProductRequest(1L, product.getCode(), "Tên sản phẩm mới", null,
                product.getDescription(), product.getMaterial(), product.getGender(), product.getPrice(), product.getCompareAtPrice(), 0L));
        assertThat(result.slug()).isEqualTo("legacy-running-link");
        assertThat(result.name()).isEqualTo("Tên sản phẩm mới");
    }

    @Test
    void optionalProductSlugStillRejectsMalformedExplicitValues() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            assertThat(validator.validate(new ProductRequest(1L, "SHOE", "Giày", null, null, null, null, null, null, null))).isEmpty();
            assertThat(validator.validate(new ProductRequest(1L, "SHOE", "Giày", "", null, null, null, null, null, null))).isEmpty();
            assertThat(validator.validate(new ProductRequest(1L, "SHOE", "Giày", "Giày chạy bộ!", null, null, null, null, null, null)))
                    .anySatisfy(error -> assertThat(error.getPropertyPath().toString()).isEqualTo("slug"));
        }
    }

    @Test
    void createIsAlwaysDraftAndBadgeIsIndependentOfLifecycle() {
        var category = product().getCategory();
        when(categories.findById(1L)).thenReturn(Optional.of(category));
        when(repository.saveAndFlush(any(Product.class))).thenAnswer(call -> {
            Product saved=call.getArgument(0); saved.setId(1L); return saved;
        });

        var result = service.create(request(null));

        assertThat(result.code()).isEqualTo("SHOE-01");
        assertThat(result.name()).isEqualTo("Giày chạy bộ");
        assertThat(result.lifecycleStatus()).isEqualTo(DRAFT);
        assertThat(result.badges()).containsExactly("SALE");
        assertThat(result.publishedAt()).isNull();
    }

    @Test
    void duplicateCodeIsRejected() {
        when(repository.findByCodeIgnoreCase("SHOE-01")).thenReturn(Optional.of(product()));
        assertThatThrownBy(() -> service.create(request(null)))
                .isInstanceOfSatisfying(ProductException.class, error -> assertThat(error.getReason()).isEqualTo(DUPLICATE_CODE));
    }

    @Test
    void duplicateSlugIsRejected() {
        when(repository.findBySlugIgnoreCase("shoe-01")).thenReturn(Optional.of(product()));
        assertThatThrownBy(() -> service.create(request(null)))
                .isInstanceOfSatisfying(ProductException.class, error -> assertThat(error.getReason()).isEqualTo(DUPLICATE_SLUG));
    }

    @Test
    void publishReportsMissingMetadataAndMissingRelations() {
        var product = product();
        product.setDescription(" ");
        product.setMaterial(null);
        product.setGender(null);
        product.setPrice(BigDecimal.ZERO);
        when(repository.findByIdForUpdate(1L)).thenReturn(Optional.of(product));

        assertThatThrownBy(() -> service.publish(1L, 0))
                .isInstanceOfSatisfying(ProductException.class, error -> {
                    assertThat(error.getReason()).isEqualTo(PUBLISH_INCOMPLETE);
                    assertThat(error.getMissingFields()).contains("description", "material", "gender", "price", "variants", "primaryImage");
                });
        assertThat(product.getLifecycleStatus()).isEqualTo(DRAFT);
    }

    @Test
    void completeProductCanPublishAndRepublishKeepsFirstPublicationDate() {
        var product = product();
        Instant firstPublication = Instant.now().minusSeconds(3600);
        product.setPublishedAt(firstPublication);
        product.setLifecycleStatus(INACTIVE);
        when(repository.findByIdForUpdate(1L)).thenReturn(Optional.of(product));
        when(relations.hasActiveVariant(1L)).thenReturn(true);
        when(relations.hasPrimaryImage(1L)).thenReturn(true);
        when(repository.saveAndFlush(product)).thenReturn(product);

        var result = service.publish(1L, 0);

        assertThat(result.lifecycleStatus()).isEqualTo(ACTIVE);
        assertThat(result.publishedAt()).isEqualTo(firstPublication);
        assertThat(result.badges()).contains("NEW", "SALE");
    }

    @Test
    void activeStatusCannotBypassPublishChecks() {
        when(repository.findByIdForUpdate(1L)).thenReturn(Optional.of(product()));
        assertThatThrownBy(() -> service.changeStatus(1L, new ProductStatusRequest(ACTIVE, 0L)))
                .isInstanceOfSatisfying(ProductException.class, error -> assertThat(error.getReason()).isEqualTo(INVALID_STATUS_TRANSITION));
    }

    @Test
    void publishedProductCannotReturnToDraft() {
        var product = product();
        product.setPublishedAt(Instant.now());
        when(repository.findByIdForUpdate(1L)).thenReturn(Optional.of(product));
        assertThatThrownBy(() -> service.changeStatus(1L, new ProductStatusRequest(DRAFT, 0L)))
                .isInstanceOfSatisfying(ProductException.class, error -> assertThat(error.getReason()).isEqualTo(INVALID_STATUS_TRANSITION));
    }

    @Test
    void orderedProductIsKeptAndChildRowsAreNotDeleted() {
        when(repository.findByIdForUpdate(1L)).thenReturn(Optional.of(product()));
        when(relations.hasOrderItems(1L)).thenReturn(true);

        assertThatThrownBy(() -> service.delete(1L, 0))
                .isInstanceOfSatisfying(ProductException.class, error -> assertThat(error.getReason()).isEqualTo(PRODUCT_IN_ORDERS));
        verify(relations, never()).deleteUnorderedCatalogRows(any());
        verify(repository, never()).delete(any(Product.class));
    }

    @Test
    void staleUpdateCannotOverwriteCurrentProduct() {
        var product = product();
        product.setVersion(2);
        when(repository.findByIdForUpdate(1L)).thenReturn(Optional.of(product));
        assertThatThrownBy(() -> service.update(1L, request(0L)))
                .isInstanceOfSatisfying(ProductException.class, error -> assertThat(error.getReason()).isEqualTo(STALE_VERSION));
        assertThat(product.getName()).isEqualTo("Giày chạy bộ");
    }

    @Test
    void updateRequiresVersion() {
        when(repository.findByIdForUpdate(1L)).thenReturn(Optional.of(product()));
        assertThatThrownBy(() -> service.update(1L, request(null)))
                .isInstanceOfSatisfying(ProductException.class, error -> assertThat(error.getReason()).isEqualTo(VERSION_REQUIRED));
    }

    @Test
    void compareAtPriceCannotBeLowerThanPrice() {
        var request = new ProductRequest(1L, "SHOE-01", "Giày", "shoe-01", null, null, null,
                new BigDecimal("500000"), new BigDecimal("400000"), null);
        assertThatThrownBy(() -> service.create(request))
                .isInstanceOfSatisfying(ProductException.class, error -> assertThat(error.getReason()).isEqualTo(INVALID_PRICE));
    }

    @Test
    void inactiveProductCanBeEditedWithoutBeingRepublished() {
        var product = product();
        product.setLifecycleStatus(INACTIVE);
        when(repository.findByIdForUpdate(1L)).thenReturn(Optional.of(product));
        when(categories.findById(1L)).thenReturn(Optional.of(product.getCategory()));
        when(repository.saveAndFlush(product)).thenReturn(product);

        var result = service.update(1L, request(0L));

        assertThat(result.lifecycleStatus()).isEqualTo(INACTIVE);
        verifyNoInteractions(relations);
    }
}
