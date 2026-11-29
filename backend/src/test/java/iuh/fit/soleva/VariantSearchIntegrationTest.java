package iuh.fit.soleva;

import com.fasterxml.jackson.databind.ObjectMapper;
import iuh.fit.soleva.core.dto.*;
import iuh.fit.soleva.core.dto.CatalogAttributeDtos.*;
import iuh.fit.soleva.core.dto.ProductVariantDtos.*;
import iuh.fit.soleva.core.entity.*;
import iuh.fit.soleva.core.repository.*;
import iuh.fit.soleva.core.service.*;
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
import org.springframework.transaction.annotation.*;

import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("dev")
@TestPropertySource(properties = "APP_DEV_ADMIN_PASSWORD=category-test-only")
@EnabledIfEnvironmentVariable(named = "CATEGORY_TEST_DB_URL", matches = "jdbc:mariadb:.*")
@Sql(scripts = "/product-relations-fixture.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS)
@Transactional
class VariantSearchIntegrationTest {
    @DynamicPropertySource static void database(DynamicPropertyRegistry properties) { CategoryApiIntegrationTest.database(properties); }
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired CategoryRepository categories;
    @Autowired ProductRepository products;
    @Autowired ColorRepository colors;
    @Autowired SizeRepository sizes;
    @Autowired VariantRepository variants;
    @Autowired ProductService productService;
    @Autowired ProductVariantService variantService;
    @Autowired CatalogAttributeService attributes;
    @Autowired InventoryService inventory;
    @Autowired JdbcTemplate jdbc;
    @Autowired ProductImageRepository images;
    @Autowired iuh.fit.soleva.infrastructure.storage.CatalogImageStorage storage;

    String unique() { return UUID.randomUUID().toString().replace("-", ""); }

    Category category() {
        var c = new Category(); c.setCode(unique()); c.setName("Nhóm giày"); c.setSlug(unique());
        return categories.saveAndFlush(c);
    }

    ColorView color() { return attributes.saveColor(null, new ColorInput(unique(), "Màu test", "#111111", true, null)); }
    SizeView size(String label) { return attributes.saveSize(null, new SizeInput(unique(), label, "T"+unique().substring(0,10), 400, true, null)); }

    ProductResponse product(Category category, Product.Gender gender, String price) {
        String code = unique();
        return productService.create(new ProductRequest(category.getId(), code, "Giày " + code, code,
                "Giày test", "Vải", gender, new BigDecimal(price), null, null));
    }

    ProductResponse product() { return product(category(), Product.Gender.UNISEX, "500000"); }
    long productVersion(Long id) { return productService.getById(id, true).version(); }

    BatchResult add(ProductResponse product, List<VariantInput> rows) {
        return variantService.createBatch(product.id(), new VariantBatch(productVersion(product.id()), rows));
    }

    VariantInput row(ColorView color, SizeView size, int stock) {
        return new VariantInput(color.id(), size.id(), unique(), stock, true);
    }

    ProductResponse publish(ProductResponse product) {
        CatalogImageTestSupport.primary(products.getReferenceById(product.id()), images, storage);
        return productService.publish(product.id(), productVersion(product.id()));
    }

    @Test void publicAttributesContainSeededColorsSizesAndSortOptions() throws Exception {
        var result = mvc.perform(get("/api/v1/catalog/attributes")).andExpect(status().isOk()).andReturn();
        var response = json.readTree(result.getResponse().getContentAsString());
        assertThat(response.get("colors").toString()).contains("WHITE", "BLACK");
        assertThat(response.get("sizes").toString()).contains("EU-36", "EU-44");
        assertThat(response.get("sortOptions").toString()).contains("price-asc", "newest");
    }

    @Test void attributesCanBeCreatedRenamedAndDeletedAndSupportHalfSizes() throws Exception {
        var color = color();
        mvc.perform(put("/api/v1/admin/colors/{id}", color.id()).with(user("a").roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(new ColorInput(color.code(), "Tên màu mới", "#ABCDEF", true, color.version()))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(1));
        mvc.perform(delete("/api/v1/admin/colors/{id}", color.id()).param("version", "1").with(user("a").roles("ADMIN")).with(csrf()))
                .andExpect(status().isNoContent());
        var size = size("40.5");
        assertThat(size.label()).isEqualTo("40.5");
        mvc.perform(delete("/api/v1/admin/sizes/{id}", size.id()).param("version", "0").with(user("a").roles("ADMIN")).with(csrf()))
                .andExpect(status().isNoContent());
    }

    @Test void hiddenAttributesAreOmittedFromPublicCatalog() throws Exception {
        String code = unique();
        var color = attributes.saveColor(null, new ColorInput(code, "Ẩn", "#000000", false, null));
        mvc.perform(get("/api/v1/catalog/attributes")).andExpect(status().isOk())
                .andExpect(jsonPath("$.colors[?(@.id == " + color.id() + ")]").isEmpty());
        mvc.perform(get("/api/v1/admin/colors").with(user("a").roles("ADMIN")))
                .andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString(code.toUpperCase())));
    }

    @Test void batchCreatesFourUniqueVariantsAndInitializesStockAndParentVersion() throws Exception {
        var product = product(); var black = color(); var white = color(); var s40 = size("40"); var s41 = size("41");
        var batch = new VariantBatch(product.version(), List.of(row(black, s40, 2), row(black, s41, 0), row(white, s40, 3), row(white, s41, 4)));
        mvc.perform(post("/api/v1/admin/products/{id}/variants/batch", product.id()).with(user("a").roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(batch)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.productVersion").value(1))
                .andExpect(jsonPath("$.variants.length()").value(4)).andExpect(jsonPath("$.variants[0].availableQuantity").value(2))
                .andExpect(jsonPath("$.variants[0].available").value(false));
        assertThat(variants.findByProductIdOrderById(product.id())).allMatch(ProductVariant::isStockInitialized);
        assertThat(jdbc.queryForObject("select sum(stock_quantity) from product_variants where product_id = ?", Integer.class, product.id())).isEqualTo(9);
    }

    @Test void skuMustBeUniqueAcrossProductsIgnoringCase() throws Exception {
        var color = color(); var size = size("40");
        var first = add(product(), List.of(row(color, size, 2))).variants().getFirst();
        var second = product();
        var batch = new VariantBatch(second.version(), List.of(new VariantInput(color.id(), size.id(), first.sku().toLowerCase(), 1, true)));
        mvc.perform(post("/api/v1/admin/products/{id}/variants/batch", second.id()).with(user("a").roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(batch)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DUPLICATE_SKU"));
    }

    @Test void existingCombinationCannotBeRecreatedEvenWhenVariantIsHidden() throws Exception {
        var product = product(); var color = color(); var size = size("40");
        var variant = add(product, List.of(row(color, size, 1))).variants().getFirst();
        variantService.update(variant.variantId(), new VariantPatch(false, variant.version()));
        var batch = new VariantBatch(productVersion(product.id()), List.of(row(color, size, 2)));
        mvc.perform(post("/api/v1/admin/products/{id}/variants/batch", product.id()).with(user("a").roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(batch)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DUPLICATE_COMBINATION"));
    }

    @Test void duplicateCombinationInsideBatchWritesNothing() throws Exception {
        var product = product(); var color = color(); var size = size("40");
        var batch = new VariantBatch(product.version(), List.of(row(color, size, 1), row(color, size, 2)));
        mvc.perform(post("/api/v1/admin/products/{id}/variants/batch", product.id()).with(user("a").roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(batch)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DUPLICATE_VARIANT"));
        assertThat(variants.findByProductIdOrderById(product.id())).isEmpty();
    }

    @Test void databaseUniqueConstraintProtectsCombination() {
        var product = product(); var color = color(); var size = size("40");
        var existing = add(product, List.of(row(color, size, 1))).variants().getFirst();
        var saved = variants.findById(existing.variantId()).orElseThrow();
        var duplicate = new ProductVariant();
        duplicate.setProduct(saved.getProduct()); duplicate.setColor(saved.getColor()); duplicate.setSize(saved.getSize()); duplicate.setSku(unique());
        assertThatThrownBy(() -> variants.saveAndFlush(duplicate)).isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
    }

    @Test void databaseUniqueConstraintProtectsSkuIgnoringCase() {
        var original = add(product(), List.of(row(color(), size("40"), 1))).variants().getFirst();
        var otherProduct = product(); var color = color(); var size = size("41");
        var duplicate = new ProductVariant();
        duplicate.setProduct(products.getReferenceById(otherProduct.id()));
        duplicate.setColor(colors.getReferenceById(color.id())); duplicate.setSize(sizes.getReferenceById(size.id()));
        duplicate.setSku(original.sku().toLowerCase());
        assertThatThrownBy(() -> variants.saveAndFlush(duplicate)).isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
    }

    @Test void missingAttributeInLaterRowDoesNotWriteEarlierRows() throws Exception {
        var product = product(); var color = color(); var size = size("40");
        var batch = new VariantBatch(product.version(), List.of(row(color, size, 1), new VariantInput(Long.MAX_VALUE, size.id(), unique(), 1, true)));
        mvc.perform(post("/api/v1/admin/products/{id}/variants/batch", product.id()).with(user("a").roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(batch)))
                .andExpect(status().isNotFound());
        assertThat(variants.findByProductIdOrderById(product.id())).isEmpty();
    }

    @Test void fractionalInitialStockIsRejected() throws Exception {
        var product = product(); var color = color(); var size = size("40");
        String body = "{\"productVersion\":0,\"variants\":[{\"colorId\":" + color.id() + ",\"sizeId\":" + size.id()
                + ",\"sku\":\"" + unique() + "\",\"initialStock\":1.5,\"active\":true}]}";
        mvc.perform(post("/api/v1/admin/products/{id}/variants/batch", product.id()).with(user("a").roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isBadRequest());
    }

    @Test void batchRejectsMissingOrHiddenAttributes() throws Exception {
        var product = product(); var size = size("40");
        var hidden = attributes.saveColor(null, new ColorInput(unique(), "Ẩn", "#000000", false, null));
        var batch = new VariantBatch(product.version(), List.of(row(hidden, size, 1)));
        mvc.perform(post("/api/v1/admin/products/{id}/variants/batch", product.id()).with(user("a").roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(batch)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INACTIVE_ATTRIBUTE"));
    }

    @Test void negativeStockAndDirectStockOrSkuMutationAreRejected() throws Exception {
        var product = product(); var color = color(); var size = size("40");
        var batch = new VariantBatch(product.version(), List.of(row(color, size, -1)));
        mvc.perform(post("/api/v1/admin/products/{id}/variants/batch", product.id()).with(user("a").roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(batch)))
                .andExpect(status().isBadRequest());
        var variant = add(product, List.of(row(color, size, 5))).variants().getFirst();
        mvc.perform(patch("/api/v1/admin/variants/{id}", variant.variantId()).with(user("a").roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"active\":true,\"version\":" + variant.version() + ",\"stockQuantity\":99}"))
                .andExpect(status().isBadRequest());
        mvc.perform(patch("/api/v1/admin/variants/{id}", variant.variantId()).with(user("a").roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"active\":true,\"version\":" + variant.version() + ",\"sku\":\"NEW-SKU\"}"))
                .andExpect(status().isBadRequest());
        assertThat(variantService.get(variant.variantId(), true).availableQuantity()).isEqualTo(5);
    }

    @Test void stockCannotBeInitializedTwice() {
        var product = product();
        var variant = add(product, List.of(row(color(), size("40"), 5))).variants().getFirst();
        assertThatThrownBy(() -> inventory.initializeStock(variant.variantId(), 20))
                .isInstanceOfSatisfying(VariantException.class, error -> assertThat(error.getCode()).isEqualTo("STOCK_ALREADY_INITIALIZED"));
    }

    @Test void staleParentVersionCannotCreateAnotherBatch() throws Exception {
        var product = product(); var color = color(); var s40 = size("40"); var s41 = size("41");
        add(product, List.of(row(color, s40, 1)));
        var stale = new VariantBatch(0L, List.of(row(color, s41, 1)));
        mvc.perform(post("/api/v1/admin/products/{id}/variants/batch", product.id()).with(user("a").roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(stale)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("STALE_VERSION"));
    }

    @Test void variantIdentityRemainsStableWhenProductIsRenamed() {
        var product = product();
        var variant = add(product, List.of(row(color(), size("40"), 2))).variants().getFirst();
        productService.update(product.id(), new ProductRequest(product.category().id(), "RENAMED-" + unique(), "Tên mới", product.slug(),
                product.description(), product.material(), product.gender(), product.price(), null, productVersion(product.id())));
        var current = variantService.get(variant.variantId(), true);
        assertThat(current.variantId()).isEqualTo(variant.variantId());
        assertThat(current.sku()).isEqualTo(variant.sku());
    }

    @Test void referencedAttributesCannotBeDeletedEvenForHiddenVariants() throws Exception {
        var product = product(); var color = color(); var size = size("40");
        add(product, List.of(new VariantInput(color.id(), size.id(), unique(), 0, false)));
        mvc.perform(delete("/api/v1/admin/colors/{id}", color.id()).param("version", "0").with(user("a").roles("ADMIN")).with(csrf()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("COLOR_IN_USE"));
        mvc.perform(delete("/api/v1/admin/sizes/{id}", size.id()).param("version", "0").with(user("a").roles("ADMIN")).with(csrf()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("SIZE_IN_USE"));
    }

    @Test void hidingLastUsableVariantOfActiveProductIsRejected() throws Exception {
        var product = product();
        var variant = add(product, List.of(row(color(), size("40"), 1))).variants().getFirst();
        publish(product);
        mvc.perform(patch("/api/v1/admin/variants/{id}", variant.variantId()).with(user("a").roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(new VariantPatch(false, variant.version()))))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("LAST_ACTIVE_VARIANT"));
    }

    @Test void editingDetailsKeepsVariantIdAndStockAndRejectsStaleVersion() throws Exception {
        var variant = add(product(), List.of(row(color(), size("40"), 5))).variants().getFirst();
        var newColor = color();
        var newSize = size("41");
        String newSku = "EDIT-" + unique().toUpperCase(Locale.ROOT);
        var patch = new VariantPatch(true, variant.version(),
                new VariantDetails(newColor.id(), newSize.id(), newSku.toLowerCase(Locale.ROOT)));

        mvc.perform(patch("/api/v1/admin/variants/{id}", variant.variantId()).with(user("a").roles("ADMIN"))
                        .with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(patch)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.variant.variantId").value(variant.variantId()))
                .andExpect(jsonPath("$.variant.sku").value(newSku))
                .andExpect(jsonPath("$.variant.color.id").value(newColor.id()))
                .andExpect(jsonPath("$.variant.size.id").value(newSize.id()))
                .andExpect(jsonPath("$.variant.availableQuantity").value(5))
                .andExpect(jsonPath("$.variant.version").value(variant.version() + 1));

        mvc.perform(patch("/api/v1/admin/variants/{id}", variant.variantId()).with(user("a").roles("ADMIN"))
                        .with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(patch)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("STALE_VERSION"));
    }

    @Test void editingDetailsRejectsAnExistingColorSizePair() throws Exception {
        var color = color();
        var size40 = size("40");
        var size41 = size("41");
        var variant = add(product(), List.of(row(color, size40, 1), row(color, size41, 1))).variants().getFirst();
        var patch = new VariantPatch(true, variant.version(),
                new VariantDetails(color.id(), size41.id(), variant.sku()));

        mvc.perform(patch("/api/v1/admin/variants/{id}", variant.variantId()).with(user("a").roles("ADMIN"))
                        .with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(patch)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DUPLICATE_COMBINATION"));
    }

    @Test void editingDetailsRejectsAnotherVariantsSku() throws Exception {
        var color = color();
        var size = size("40");
        var first = add(product(), List.of(row(color, size, 1))).variants().getFirst();
        var other = add(product(), List.of(row(color, size, 1))).variants().getFirst();
        var patch = new VariantPatch(true, first.version(),
                new VariantDetails(color.id(), size.id(), other.sku()));

        mvc.perform(patch("/api/v1/admin/variants/{id}", first.variantId()).with(user("a").roles("ADMIN"))
                        .with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(patch)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DUPLICATE_SKU"));
    }

    @Test void orderedVariantDetailsAreProtectedWhileSalesStatusCanStillChange() throws Exception {
        var variant = add(product(), List.of(row(color(), size("40"), 1))).variants().getFirst();
        CatalogPurchaseFixture.purchaseVariant(jdbc, variant.variantId(), 501, "COMPLETED");
        var hidden = variantService.update(variant.variantId(), new VariantPatch(false, variant.version())).variant();
        assertThat(hidden.active()).isFalse();
        var patch = new VariantPatch(false, hidden.version(),
                new VariantDetails(hidden.color().id(), hidden.size().id(), "EDIT-" + unique()));

        mvc.perform(patch("/api/v1/admin/variants/{id}", hidden.variantId()).with(user("a").roles("ADMIN"))
                        .with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(patch)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("VARIANT_IN_ORDERS"));
    }

    @Test void orderedVariantCannotBeDeleted() throws Exception {
        var product = product();
        var variant = add(product, List.of(row(color(), size("40"), 1))).variants().getFirst();
        CatalogPurchaseFixture.purchaseVariant(jdbc,variant.variantId(),501,"COMPLETED");
        mvc.perform(delete("/api/v1/admin/variants/{id}", variant.variantId()).param("version", Long.toString(variant.version()))
                        .with(user("a").roles("ADMIN")).with(csrf()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("VARIANT_IN_ORDERS"));
    }

    @Test void unreferencedVariantCanBeDeleted() throws Exception {
        var product = product();
        var variant = add(product, List.of(row(color(), size("40"), 1))).variants().getFirst();
        mvc.perform(delete("/api/v1/admin/variants/{id}", variant.variantId()).param("version", Long.toString(variant.version()))
                        .with(user("a").roles("ADMIN")).with(csrf()))
                .andExpect(status().isNoContent());
        assertThat(variants.findById(variant.variantId())).isEmpty();
    }

    @Test void publicVariantsReturnActualAvailabilityAndHideDraftProducts() throws Exception {
        var product = product(); var color = color();
        var batch = add(product, List.of(row(color, size("40"), 0), row(color, size("41"), 4)));
        publish(product);
        mvc.perform(get("/api/v1/products/{id}/variants", product.id())).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].availableQuantity").value(0)).andExpect(jsonPath("$[0].available").value(false))
                .andExpect(jsonPath("$[1].availableQuantity").value(4)).andExpect(jsonPath("$[1].available").value(true));
        assertThat(variantService.resolvePurchasableVariant(batch.variants().getLast().variantId()).sku()).isEqualTo(batch.variants().getLast().sku());
    }

    @Test void colorAndSizeMustMatchSameVariantAndPaginationDoesNotDuplicateProduct() throws Exception {
        var product = product(); var black = color(); var white = color(); var s40 = size("40"); var s41 = size("41");
        add(product, List.of(row(black, s40, 2), row(white, s41, 3)));
        publish(product);
        mvc.perform(get("/api/v1/products").param("q", product.code()).param("colorIds", black.id().toString()).param("sizeIds", s41.id().toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/v1/products").param("q", product.code()).param("colorIds", black.id() + "," + white.id()).param("sizeIds", s40.id() + "," + s41.id()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.items.length()").value(1));
    }

    @Test void availabilityIsEvaluatedWithinSelectedColorAndSize() throws Exception {
        var product = product(); var black = color(); var white = color(); var s40 = size("40"); var s41 = size("41");
        add(product, List.of(row(black, s40, 0), row(white, s41, 7)));
        publish(product);
        mvc.perform(get("/api/v1/products").param("q", product.code()).param("colorIds", black.id().toString()).param("sizeIds", s40.id().toString()).param("availability", "true"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/v1/products").param("q", product.code()).param("colorIds", black.id().toString()).param("sizeIds", s40.id().toString()).param("availability", "false"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(get("/api/v1/products").param("q", product.code()).param("colorIds", black.id().toString()).param("sizeIds", s41.id().toString()).param("availability", "false"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test void combinesCategoryGenderAndInclusivePriceRange() throws Exception {
        var category = category();
        var match = product(category, Product.Gender.FEMALE, "500000");
        product(category, Product.Gender.MALE, "500000");
        product(category, Product.Gender.FEMALE, "600000");
        product(category(), Product.Gender.FEMALE, "500000");
        mvc.perform(get("/api/v1/admin/products").with(user("a").roles("ADMIN")).param("categoryIds", category.getId().toString())
                        .param("gender", "FEMALE").param("minPrice", "500000").param("maxPrice", "500000"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].id").value(match.id()));
    }

    @Test void priceSortingUsesIdTieBreakerAcrossPages() throws Exception {
        var category = category();
        var first = product(category, Product.Gender.UNISEX, "500000");
        var second = product(category, Product.Gender.UNISEX, "500000");
        var third = product(category, Product.Gender.UNISEX, "500000");
        mvc.perform(get("/api/v1/admin/products").with(user("a").roles("ADMIN")).param("categoryId", category.getId().toString()).param("sort", "price-asc").param("size", "2"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].id").value(first.id())).andExpect(jsonPath("$.items[1].id").value(second.id()));
        mvc.perform(get("/api/v1/admin/products").with(user("a").roles("ADMIN")).param("categoryId", category.getId().toString()).param("sort", "price-asc").param("size", "2").param("page", "1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(1)).andExpect(jsonPath("$.items[0].id").value(third.id()));
    }

    @Test void invalidFiltersAndUnknownSortAreRejected() throws Exception {
        mvc.perform(get("/api/v1/products?minPrice=10&maxPrice=1")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/products?sort=drop-table")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/products?categoryId=1&categoryIds=1,2")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/products?colorIds=-1")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/products?lifecycleStatus=DRAFT")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/products?q=" + unique())).andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(0));
    }

    @Test void adminVariantAndAttributeMutationsRequireRoleAndCsrf() throws Exception {
        mvc.perform(get("/api/v1/admin/colors")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/admin/sizes").with(user("c").roles("CUSTOMER"))).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/admin/products/1/variants/batch").with(user("a").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void batchRollsBackWhenSecondInventoryInitializationFails() {
        var product = product();
        var white = colors.findByCodeIgnoreCase("WHITE").orElseThrow();
        var s40 = sizes.findByCodeIgnoreCase("EU-40").orElseThrow();
        var s41 = sizes.findByCodeIgnoreCase("EU-41").orElseThrow();
        try {
            // Gọi Java service trực tiếp để kiểm tra lỗi kho giữa transaction; HTTP đã chặn stock âm sớm hơn.
            var batch = new VariantBatch(product.version(), List.of(new VariantInput(white.getId(), s40.getId(), unique(), 2, true),
                    new VariantInput(white.getId(), s41.getId(), unique(), -1, true)));
            assertThatThrownBy(() -> variantService.createBatch(product.id(), batch)).isInstanceOf(VariantException.class);
            assertThat(variants.findByProductIdOrderById(product.id())).isEmpty();
            assertThat(productVersion(product.id())).isEqualTo(product.version());
        } finally {
            productService.delete(product.id(), productVersion(product.id()));
            categories.deleteById(product.category().id());
        }
    }

    @Test @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void concurrentRequestsForSameCombinationHaveExactlyOneWinner() throws Exception {
        var product = product();
        long colorId = colors.findByCodeIgnoreCase("WHITE").orElseThrow().getId();
        long sizeId = sizes.findByCodeIgnoreCase("EU-40").orElseThrow().getId();
        var gate = new CountDownLatch(1);
        var executor = Executors.newFixedThreadPool(2);
        try {
            Callable<Boolean> attempt = () -> {
                gate.await();
                try {
                    variantService.createBatch(product.id(), new VariantBatch(product.version(), List.of(new VariantInput(colorId, sizeId, unique(), 1, true))));
                    return true;
                } catch (VariantException | org.springframework.dao.DataIntegrityViolationException exception) { return false; }
            };
            var a = executor.submit(attempt); var b = executor.submit(attempt); gate.countDown();
            assertThat(List.of(a.get(20, TimeUnit.SECONDS), b.get(20, TimeUnit.SECONDS))).containsExactlyInAnyOrder(true, false);
            assertThat(variants.findByProductIdOrderById(product.id())).hasSize(1);
        } finally {
            executor.shutdownNow();
            productService.delete(product.id(), productVersion(product.id()));
            categories.deleteById(product.category().id());
        }
    }
}
