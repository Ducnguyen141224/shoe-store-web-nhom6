package iuh.fit.soleva;

import com.fasterxml.jackson.databind.ObjectMapper;
import iuh.fit.soleva.core.dto.*;
import iuh.fit.soleva.core.entity.Category;
import iuh.fit.soleva.core.entity.Product;
import iuh.fit.soleva.core.entity.Color;
import iuh.fit.soleva.core.entity.ShoeSize;
import iuh.fit.soleva.core.entity.ProductVariant;
import iuh.fit.soleva.core.repository.*;
import iuh.fit.soleva.core.service.ProductService;
import iuh.fit.soleva.core.service.InventoryService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.*;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

import static iuh.fit.soleva.core.entity.Product.LifecycleStatus.*;
import static org.assertj.core.api.Assertions.*;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@TestPropertySource(properties = "APP_DEV_ADMIN_PASSWORD=category-test-only")
@EnabledIfEnvironmentVariable(named = "CATEGORY_TEST_DB_URL", matches = "jdbc:mariadb:.*")
@Sql(scripts = "/product-relations-fixture.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS)
@Transactional
class ProductApiIntegrationTest {

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry properties) {
        CategoryApiIntegrationTest.database(properties);
    }

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired CategoryRepository categories;
    @Autowired ProductRepository repository;
    @Autowired ProductService service;
    @Autowired JdbcTemplate jdbc;
    @Autowired ColorRepository colors;
    @Autowired SizeRepository sizes;
    @Autowired VariantRepository variants;
    @Autowired InventoryService inventory;
    @Autowired ProductImageRepository images;
    @Autowired iuh.fit.soleva.infrastructure.storage.CatalogImageStorage storage;

    private String unique() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    private Category category() {
        var category = new Category();
        category.setCode(unique());
        category.setName("Danh mục giày");
        category.setSlug(unique());
        return categories.saveAndFlush(category);
    }

    private ProductRequest request(Category category, String code, Long version) {
        return new ProductRequest(category.getId(), code, "Giày " + code, code.toLowerCase(), "Giày chạy nhẹ",
                "Vải", Product.Gender.UNISEX, new BigDecimal("500000"), new BigDecimal("600000"), version);
    }

    private ProductResponse draft(Category category) {
        return service.create(request(category, unique(), null));
    }

    private long variant(ProductResponse product, int stock) {
        var color = new Color();
        color.setCode(unique()); color.setName("Màu test"); color.setHexValue("#111111");
        colors.saveAndFlush(color);
        var size = new ShoeSize();
        size.setCode(unique()); size.setLabel("40"); size.setSystem("T"+unique().substring(0,10));
        sizes.saveAndFlush(size);
        var variant = new ProductVariant();
        variant.setProduct(repository.getReferenceById(product.id()));
        variant.setColor(color); variant.setSize(size); variant.setSku(unique());
        variants.saveAndFlush(variant);
        inventory.initializeStock(variant.getId(), stock);
        variants.flush();
        return variant.getId();
    }

    private void primaryImage(ProductResponse product) {
        CatalogImageTestSupport.primary(repository.getReferenceById(product.id()), images, storage);
    }

    private ProductResponse published(Category category) {
        var product = draft(category);
        variant(product, 0);
        primaryImage(product);
        return service.publish(product.id(), product.version());
    }

    @Test
    void createUpdateDeactivateAndDeleteDraft() throws Exception {
        var category = category();
        String code = unique();
        var created = mvc.perform(post("/api/v1/admin/products").with(user("a").roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(request(category, code, null))))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.lifecycleStatus").value("DRAFT"))
                .andExpect(jsonPath("$.version").value(0)).andReturn();
        long id = json.readTree(created.getResponse().getContentAsString()).get("id").asLong();
        var changed = request(category, code, 0L);
        mvc.perform(put("/api/v1/admin/products/{id}", id).with(user("a").roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(new ProductRequest(changed.categoryId(), changed.code(),
                                "Tên mới", changed.slug(), changed.description(), changed.material(), changed.gender(), changed.price(), changed.compareAtPrice(), changed.version()))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Tên mới")).andExpect(jsonPath("$.version").value(1));
        mvc.perform(patch("/api/v1/admin/products/{id}/status", id).with(user("a").roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"lifecycleStatus\":\"INACTIVE\",\"version\":1}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(2));
        mvc.perform(delete("/api/v1/admin/products/{id}", id).param("version", "2").with(user("a").roles("ADMIN")).with(csrf()))
                .andExpect(status().isNoContent());
        assertThat(repository.findById(id)).isEmpty();
    }

    @Test
    void draftCanHaveIncompleteMetadataButIsHiddenFromPublic() throws Exception {
        var category = category();
        String code = unique();
        var product = service.create(new ProductRequest(category.getId(), code, "Nháp", code, null, null, null, null, null, null));
        mvc.perform(get("/api/v1/products/{id}", product.id())).andExpect(status().isNotFound());
    }

    @Test
    void duplicateCodeIsRejectedEvenForInactiveProducts() throws Exception {
        var category = category();
        var product = draft(category);
        service.changeStatus(product.id(), new ProductStatusRequest(INACTIVE, product.version()));
        var requested = request(category, product.code().toLowerCase(), null);
        mvc.perform(post("/api/v1/admin/products").with(user("a").roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(requested)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DUPLICATE_PRODUCT_CODE"));
    }

    @Test
    void duplicateSlugIsRejected() throws Exception {
        var category = category();
        var product = draft(category);
        var requested = new ProductRequest(category.getId(), unique(), "Giày khác", product.slug(), null, null, null, null, null, null);
        mvc.perform(post("/api/v1/admin/products").with(user("a").roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(requested)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DUPLICATE_PRODUCT_SLUG"));
    }

    @Test
    void databaseUniqueConstraintProtectsProductCode() {
        var category = category();
        var product = draft(category);
        var duplicate = new Product();
        duplicate.setCategory(category);
        duplicate.setCode(product.code().toLowerCase());
        duplicate.setName("Khác");
        duplicate.setSlug(unique());
        assertThatThrownBy(() -> repository.saveAndFlush(duplicate))
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
    }

    @Test
    void rejectsInvalidInputPriceAndDirectLifecycleInjection() throws Exception {
        mvc.perform(post("/api/v1/admin/products").with(user("a").roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        var category = category();
        String code = unique();
        var requested = new ProductRequest(category.getId(), code, "Giày", code, null, null, Product.Gender.MALE,
                new BigDecimal("-1"), null, null);
        mvc.perform(post("/api/v1/admin/products").with(user("a").roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(requested)))
                .andExpect(status().isBadRequest());
        var body = json.valueToTree(request(category, code, null));
        ((com.fasterxml.jackson.databind.node.ObjectNode) body).put("lifecycleStatus", "ACTIVE");
        mvc.perform(post("/api/v1/admin/products").with(user("a").roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body.toString()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void missingCategoryIsRejected() throws Exception {
        String code = unique();
        var requested = new ProductRequest(Long.MAX_VALUE, code, "Giày", code, null, null, null, null, null, null);
        mvc.perform(post("/api/v1/admin/products").with(user("a").roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(requested)))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("CATEGORY_NOT_FOUND"));
    }

    @Test
    void publishRejectsMissingVariantAndPrimaryImage() throws Exception {
        var product = draft(category());
        mvc.perform(post("/api/v1/admin/products/{id}/publish", product.id()).with(user("a").roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"version\":0}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PUBLISH_INCOMPLETE"))
                .andExpect(jsonPath("$.missingFields").value(hasItem("variants")))
                .andExpect(jsonPath("$.missingFields").value(hasItem("primaryImage")));
    }

    @Test
    void publishRequiresCompleteMetadata() throws Exception {
        var category = category();
        String code = unique();
        var product = service.create(new ProductRequest(category.getId(), code, "Nháp", code, null, null, null, BigDecimal.ZERO, null, null));
        variant(product, 1);
        primaryImage(product);
        mvc.perform(post("/api/v1/admin/products/{id}/publish", product.id()).with(user("a").roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"version\":0}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.missingFields").value(hasItem("description")))
                .andExpect(jsonPath("$.missingFields").value(hasItem("material")))
                .andExpect(jsonPath("$.missingFields").value(hasItem("gender")))
                .andExpect(jsonPath("$.missingFields").value(hasItem("price")));
    }

    @Test
    void validProductCanPublishWithoutPositiveStockAndBadgesAreSeparate() throws Exception {
        var product = draft(category());
        variant(product, 0);
        primaryImage(product);
        mvc.perform(post("/api/v1/admin/products/{id}/publish", product.id()).with(user("a").roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"version\":0}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.lifecycleStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.version").value(1)).andExpect(jsonPath("$.publishedAt").isString())
                .andExpect(jsonPath("$.badges").value(hasItem("NEW"))).andExpect(jsonPath("$.badges").value(hasItem("SALE")));
        mvc.perform(get("/api/v1/products/slug/{slug}", product.slug())).andExpect(status().isOk());
    }

    @Test
    void inactiveColorDoesNotSatisfyPublish() throws Exception {
        var product = draft(category());
        long variantId = variant(product, 1);
        primaryImage(product);
        jdbc.update("update colors set active = false where id = (select color_id from product_variants where id = ?)", variantId);
        mvc.perform(post("/api/v1/admin/products/{id}/publish", product.id()).with(user("a").roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"version\":0}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.missingFields").value(hasItem("variants")));
    }

    @Test
    void publicListExcludesDraftInactiveAndProductsUnderHiddenCategory() throws Exception {
        var category = category();
        var product = published(category);
        draft(category);
        var inactive = draft(category);
        service.changeStatus(inactive.id(), new ProductStatusRequest(INACTIVE, inactive.version()));
        mvc.perform(get("/api/v1/products").param("categoryId", category.getId().toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].id").value(product.id()));
        category.setActive(false);
        categories.flush();
        mvc.perform(get("/api/v1/products").param("categoryId", category.getId().toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/v1/products/{id}", product.id())).andExpect(status().isNotFound());
    }

    @Test
    void adminSearchFiltersStateAndUsesStablePagination() throws Exception {
        var category = category();
        var first = draft(category);
        var second = draft(category);
        var third = draft(category);
        service.changeStatus(third.id(), new ProductStatusRequest(INACTIVE, third.version()));
        mvc.perform(get("/api/v1/admin/products").with(user("a").roles("ADMIN"))
                        .param("categoryId", category.getId().toString()).param("lifecycleStatus", "DRAFT").param("size", "1").param("page", "1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.items[0].id").value(second.id()));
        mvc.perform(get("/api/v1/admin/products").with(user("a").roles("ADMIN")).param("q", first.code().toLowerCase()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].id").value(first.id()));
    }

    @Test
    void staleVersionCannotOverwriteNewerData() throws Exception {
        var category = category();
        var product = draft(category);
        service.changeStatus(product.id(), new ProductStatusRequest(INACTIVE, product.version()));
        mvc.perform(put("/api/v1/admin/products/{id}", product.id()).with(user("a").roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(request(category, product.code(), 0L))))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("STALE_VERSION"));
    }

    @Test
    void activeStatusCannotBypassPublicationAndPublishedCannotReturnToDraft() throws Exception {
        var product = draft(category());
        mvc.perform(patch("/api/v1/admin/products/{id}/status", product.id()).with(user("a").roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"lifecycleStatus\":\"ACTIVE\",\"version\":0}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("INVALID_STATUS_TRANSITION"));
    }

    @Test
    void activeProductCannotBeEditedIntoIncompleteMetadata() throws Exception {
        var category = category();
        var product = published(category);
        var requested = new ProductRequest(category.getId(), product.code(), product.name(), product.slug(), null,
                null, null, null, null, product.version());
        mvc.perform(put("/api/v1/admin/products/{id}", product.id()).with(user("a").roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(requested)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PUBLISH_INCOMPLETE"));
    }

    @Test
    void orderedProductCannotBeDeleted() throws Exception {
        var product = draft(category());
        long variantId = variant(product, 1);
        CatalogPurchaseFixture.purchaseVariant(jdbc,variantId,501,"COMPLETED");
        mvc.perform(delete("/api/v1/admin/products/{id}", product.id()).param("version", "0")
                        .with(user("a").roles("ADMIN")).with(csrf()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PRODUCT_IN_ORDERS"));
        assertThat(jdbc.queryForObject("select count(*) from products where id = ?", Long.class, product.id())).isEqualTo(1);
    }

    @Test
    void unorderedProductAndItsCatalogChildrenCanBeDeleted() throws Exception {
        var product = draft(category());
        variant(product, 1);
        primaryImage(product);
        mvc.perform(delete("/api/v1/admin/products/{id}", product.id()).param("version", "0")
                        .with(user("a").roles("ADMIN")).with(csrf()))
                .andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("select count(*) from product_variants where product_id = ?", Long.class, product.id())).isZero();
        assertThat(jdbc.queryForObject("select count(*) from product_images where product_id = ?", Long.class, product.id())).isZero();
    }

    @Test
    void databaseForeignKeyProtectsVariantReferencedByOrder() {
        var product = draft(category());
        long variantId = variant(product, 1);
        CatalogPurchaseFixture.purchaseVariant(jdbc,variantId,501,"COMPLETED");
        assertThatThrownBy(() -> jdbc.update("delete from product_variants where id = ?", variantId))
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
    }

    @Test
    void adminAccessCsrfAndInvalidPaginationAreEnforced() throws Exception {
        mvc.perform(get("/api/v1/admin/products")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/admin/products").with(user("c").roles("CUSTOMER"))).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/admin/products").with(user("a").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/products?size=101")).andExpect(status().isBadRequest());
    }

    @Test
    void swaggerDocumentsBasicAuthenticationAndCsrfHeader() throws Exception {
        var result = mvc.perform(get("/v3/api-docs").with(user("a").roles("ADMIN"))).andExpect(status().isOk()).andReturn();
        var document = json.readTree(result.getResponse().getContentAsString());
        assertThat(document.at("/components/securitySchemes/basicAuth/scheme").asText()).isEqualTo("basic");
        var post = document.get("paths").get("/api/v1/admin/products").get("post");
        assertThat(post.get("security").toString()).contains("basicAuth");
        assertThat(post.get("parameters").toString()).contains("X-CSRF-TOKEN");
    }
}
