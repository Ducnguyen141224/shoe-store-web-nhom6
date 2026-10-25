package iuh.fit.soleva;

import com.fasterxml.jackson.databind.ObjectMapper;
import iuh.fit.soleva.core.dto.*;
import iuh.fit.soleva.core.dto.ProductImageDtos.*;
import iuh.fit.soleva.core.dto.ProductVariantDtos.*;
import iuh.fit.soleva.core.entity.*;
import iuh.fit.soleva.core.model.CatalogCustomerPrincipal;
import iuh.fit.soleva.core.repository.*;
import iuh.fit.soleva.core.service.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.userdetails.User;
import org.springframework.test.context.*;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import java.math.BigDecimal;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("dev")
@TestPropertySource(properties = {"APP_DEV_ADMIN_PASSWORD=category-test-only", "APP_DEV_CUSTOMER_PASSWORD=customer-test-only", "APP_DEV_CUSTOMER_ID=501"})
@EnabledIfEnvironmentVariable(named = "CATEGORY_TEST_DB_URL", matches = "jdbc:mariadb:.*")
@Sql(scripts = "/product-relations-fixture.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS)
@Transactional
class CatalogCompletionIntegrationTest {
    @DynamicPropertySource static void database(DynamicPropertyRegistry p) { CategoryApiIntegrationTest.database(p); }
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired CategoryService categories;
    @Autowired ProductService products;
    @Autowired ProductRepository productRepository;
    @Autowired ProductVariantService variants;
    @Autowired ProductImageService images;
    @Autowired ColorRepository colors;
    @Autowired SizeRepository sizes;
    @Autowired ProductImageRepository imageRepository;
    @Autowired ContentPageService pages;
    @Autowired JdbcTemplate jdbc;
    @Autowired ProductReviewService reviewService;
    @Autowired CatalogAttributeService attributes;
    @Autowired PlatformTransactionManager transactionManager;
    @Autowired iuh.fit.soleva.infrastructure.storage.CatalogImageStorage storage;

    String unique() { return UUID.randomUUID().toString().replace("-", ""); }
    Long color(String code) { return colors.findByCodeIgnoreCase(code).orElseThrow().getId(); }
    Long size(String code) { return sizes.findByCodeIgnoreCase("EU-" + code).orElseThrow().getId(); }
    long version(Long id) { return products.getById(id, true).version(); }
    MockMultipartFile png() { return new MockMultipartFile("file", "shoe.png", "image/png", CatalogImageTestSupport.pixels("png")); }
    ProductResponse draft() {
        String code = unique();
        var c = categories.create(new CategoryRequest(code, "Danh mục demo", code, null, true));
        return products.create(new ProductRequest(c.id(), code, "Giày demo", code, "Mô tả sản phẩm", "Vải", Product.Gender.UNISEX, new BigDecimal("500000"), null, null));
    }
    BatchResult matrix(ProductResponse p) {
        return variants.createBatch(p.id(), new VariantBatch(version(p.id()), List.of(
                new VariantInput(color("WHITE"), size("40"), unique(), 5, true),
                new VariantInput(color("WHITE"), size("41"), unique(), 0, true),
                new VariantInput(color("BLACK"), size("42"), unique(), 3, true))));
    }
    ImageResult upload(ProductResponse p, Long colorId) { return images.upload(p.id(), version(p.id()), colorId, "Giày demo", png()); }
    ProductResponse active() {
        var p = draft(); matrix(p); upload(p, null);
        return products.publish(p.id(), version(p.id()));
    }
    ResultActions getDetail(ProductResponse p, String color, String size) throws Exception {
        var request = get("/api/v1/products/{id}/detail", p.id());
        if (color != null) request.param("colorId", color);
        if (size != null) request.param("sizeId", size);
        return mvc.perform(request);
    }
    long purchase(ProductResponse p, long customer, String status) {
        long variantId = variants.list(p.id(), true).getFirst().variantId();
        jdbc.update("insert into orders(user_id,status) values (?,?)", customer, status);
        long orderId = jdbc.queryForObject("select last_insert_id()", Long.class);
        jdbc.update("insert into order_items(order_id,variant_id) values (?,?)", orderId, variantId);
        return jdbc.queryForObject("select last_insert_id()", Long.class);
    }
    ResultActions review(ProductResponse p, long item, long customer, int rating, String content) throws Exception {
        return mvc.perform(post("/api/v1/products/{id}/reviews", p.id()).with(user(new Customer(customer))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(new ReviewDtos.ReviewInput(item, rating, content))));
    }
    static class Customer extends User implements CatalogCustomerPrincipal {
        final Long id;
        Customer(long id) { super("customer", "unused", AuthorityUtils.createAuthorityList("ROLE_CUSTOMER")); this.id = id; }
        @Override public Long getUserId() { return id; }
    }

    @Test void uploadPublishSelectAndQuoteRealVariantThroughHttp() throws Exception {
        var p = draft(); var rows = matrix(p);
        var result = mvc.perform(multipart("/api/v1/admin/products/{id}/images", p.id()).file(png())
                        .param("productVersion", "" + rows.productVersion()).with(user("admin").roles("ADMIN")).with(csrf()))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.images[0].primaryImage").value(true)).andReturn();
        var gallery = json.readTree(result.getResponse().getContentAsString());
        mvc.perform(post("/api/v1/admin/products/{id}/publish", p.id()).with(user("a").roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"version\":" + gallery.get("productVersion") + "}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.lifecycleStatus").value("ACTIVE"));
        getDetail(p, "" + color("WHITE"), "" + size("40")).andExpect(status().isOk())
                .andExpect(jsonPath("$.selectedVariant.variantId").value(rows.variants().getFirst().variantId()))
                .andExpect(jsonPath("$.selectedVariant.availableQuantity").value(5)).andExpect(jsonPath("$.canAddToCart").value(true));
        mvc.perform(get("/api/v1/variants/{id}/quote", rows.variants().getFirst().variantId()).param("quantity", "2"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalPrice").value(1000000))
                .andExpect(jsonPath("$.imageUrl").value(gallery.get("images").get(0).get("url").asText()));
        mvc.perform(get(gallery.get("images").get(0).get("url").asText())).andExpect(status().isOk())
                .andExpect(content().contentType("image/png")).andExpect(header().string("X-Content-Type-Options", "nosniff"));
    }

    @Test void detailHasNoImplicitSizeAndOnlySizesInStockForSelectedColor() throws Exception {
        var p = active();
        getDetail(p, "" + color("WHITE"), null).andExpect(status().isOk()).andExpect(jsonPath("$.canAddToCart").value(false))
                .andExpect(jsonPath("$.availableSizes.length()").value(1)).andExpect(jsonPath("$.availableSizes[0].id").value(size("40")));
        getDetail(p, "" + color("BLACK"), null).andExpect(status().isOk()).andExpect(jsonPath("$.selectedVariant").isEmpty())
                .andExpect(jsonPath("$.availableSizes[0].id").value(size("42")));
    }

    @Test void rejectsSizeWithoutColorAndMismatchedCombination() throws Exception {
        var p = active();
        getDetail(p, null, "" + size("40")).andExpect(status().isBadRequest());
        getDetail(p, "" + color("WHITE"), "" + size("42")).andExpect(status().isBadRequest());
        getDetail(p, "99999999", null).andExpect(status().isBadRequest());
    }

    @Test void validOutOfStockVariantIsReturnedWithoutAllowingAdd() throws Exception {
        var p = active();
        getDetail(p, "" + color("WHITE"), "" + size("41")).andExpect(status().isOk())
                .andExpect(jsonPath("$.selectedVariant.availableQuantity").value(0)).andExpect(jsonPath("$.canAddToCart").value(false));
        Long id = variants.list(p.id(), false).stream().filter(v -> v.size().id().equals(size("41"))).findFirst().orElseThrow().variantId();
        mvc.perform(get("/api/v1/variants/{id}/quote", id)).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("INSUFFICIENT_STOCK"));
    }

    @Test void quoteRejectsInvalidOrExcessQuantity() throws Exception {
        var p = active(); var v = variants.list(p.id(), false).getFirst();
        mvc.perform(get("/api/v1/variants/{id}/quote", v.variantId()).param("quantity", "6")).andExpect(status().isConflict());
        mvc.perform(get("/api/v1/variants/{id}/quote", v.variantId()).param("quantity", "0")).andExpect(status().isBadRequest());
    }

    @Test void galleryFollowsColorAndDoesNotShowOtherColorImages() throws Exception {
        var p = draft(); matrix(p); upload(p, color("WHITE")); upload(p, color("BLACK"));
        products.publish(p.id(), version(p.id()));
        getDetail(p, "" + color("BLACK"), null).andExpect(status().isOk())
                .andExpect(jsonPath("$.gallery.length()").value(1)).andExpect(jsonPath("$.gallery[0].colorId").value(color("BLACK")));
        mvc.perform(get("/api/v1/products/slug/{slug}/detail", p.slug())).andExpect(status().isOk()).andExpect(jsonPath("$.product.id").value(p.id()));
    }

    @Test void publicDetailAndReviewsHideDraftAndInactiveProduct() throws Exception {
        var p = draft();
        getDetail(p, null, null).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/products/{id}/reviews", p.id())).andExpect(status().isNotFound());
    }

    @Test void switchPrimaryReorderAndDeleteKeepsSnapshotFileAndPromotesAnother() throws Exception {
        var p = draft(); var first = upload(p, null).images().getFirst();
        var second = upload(p, null).images().getLast();
        var changed = images.update(second.id(), new ImagePatch(second.version(), "Mặt bên", 0, true));
        assertThat(changed.images()).filteredOn(ImageView::primaryImage).extracting(ImageView::id).containsExactly(second.id());
        var current = changed.images().stream().filter(i -> i.id().equals(second.id())).findFirst().orElseThrow();
        var deleted = images.delete(current.id(), current.version());
        assertThat(deleted.images()).singleElement().satisfies(i -> { assertThat(i.id()).isEqualTo(first.id()); assertThat(i.primaryImage()).isTrue(); });
        mvc.perform(get(second.url())).andExpect(status().isOk()).andExpect(content().bytes(CatalogImageTestSupport.pixels("png")));
    }

    @Test void productDeletionRemovesMetadataAndKeepsOldImageUrl() throws Exception {
        var p = draft(); var image = upload(p, null).images().getFirst();
        products.delete(p.id(), version(p.id()));
        assertThat(imageRepository.findById(image.id())).isEmpty();
        mvc.perform(get(image.url())).andExpect(status().isOk());
    }

    @Test void cannotDeleteLastActiveImage() throws Exception {
        var p = active(); var image = images.list(p.id()).images().getFirst();
        mvc.perform(delete("/api/v1/admin/product-images/{id}", image.id()).param("version", "" + image.version())
                        .with(user("a").roles("ADMIN")).with(csrf()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("LAST_PRODUCT_IMAGE"));
    }

    @Test void staleImageAndProductVersionsAreRejected() throws Exception {
        var p = draft(); var image = upload(p, null).images().getFirst();
        mvc.perform(multipart("/api/v1/admin/products/{id}/images", p.id()).file(png()).param("productVersion", "0")
                        .with(user("a").roles("ADMIN")).with(csrf())).andExpect(status().isConflict());
    }

    @Test void imagePatchChecksVersionAndColorDeletionSeesImageReferences() throws Exception {
        var p = draft();
        var color = attributes.saveColor(null, new CatalogAttributeDtos.ColorInput(unique(), "Màu ảnh", "#123456", true, null));
        var image = upload(p, color.id()).images().getFirst();
        images.update(image.id(), new ImagePatch(image.version(), "Mô tả mới", 2, true));
        mvc.perform(patch("/api/v1/admin/product-images/{id}", image.id()).with(user("a").roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(new ImagePatch(image.version(), "Cũ", 0, true))))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("STALE_VERSION"));
    }

    @Test void colorUsedOnlyByImageCannotBeDeleted() throws Exception {
        var p = draft();
        var color = attributes.saveColor(null, new CatalogAttributeDtos.ColorInput(unique(), "Màu ảnh", "#123456", true, null));
        upload(p, color.id());
        mvc.perform(delete("/api/v1/admin/colors/{id}", color.id()).param("version", "" + color.version()).with(user("a").roles("ADMIN")).with(csrf()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("COLOR_IN_USE"));
    }

    @Test @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void failedTransactionDiscardsOnlyItsNewUpload() {
        var p = draft(); var url = new AtomicReference<String>();
        try {
            var tx = new TransactionTemplate(transactionManager);
            assertThatThrownBy(() -> tx.execute(status -> {
                url.set(upload(p, null).images().getFirst().url());
                throw new IllegalStateException("force rollback");
            })).isInstanceOf(IllegalStateException.class);
            assertThat(images.list(p.id()).images()).isEmpty();
            assertThat(version(p.id())).isZero();
            assertThatThrownBy(() -> storage.read(url.get().substring(url.get().lastIndexOf('/') + 1)))
                    .isInstanceOfSatisfying(CatalogException.class, e -> assertThat(e.getStatus()).isEqualTo(404));
        } finally {
            products.delete(p.id(), version(p.id())); categories.delete(p.category().id());
        }
    }

    @Test @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void concurrentReviewRequestsCreateExactlyOneReview() throws Exception {
        var tx = new TransactionTemplate(transactionManager);
        var p = tx.execute(status -> active());
        Long item = tx.execute(status -> purchase(p, 501, "COMPLETED"));
        Long orderId = jdbc.queryForObject("select order_id from order_items where id=?", Long.class, item);
        var pool = Executors.newFixedThreadPool(2);
        var gate = new CountDownLatch(1);
        try {
            Callable<String> submit = () -> {
                gate.await(5, TimeUnit.SECONDS);
                try { reviewService.create(p.id(), 501L, new ReviewDtos.ReviewInput(item, 5, "Đã mua hàng")); return "CREATED"; }
                catch (CatalogException ex) { return ex.getCode(); }
            };
            var first = pool.submit(submit); var second = pool.submit(submit); gate.countDown();
            assertThat(List.of(first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder("CREATED", "DUPLICATE_REVIEW");
            assertThat(jdbc.queryForObject("select count(*) from product_reviews where order_item_id=?", Long.class, item)).isEqualTo(1);
        } finally {
            pool.shutdownNow();
            jdbc.update("delete from product_reviews where order_item_id=?", item);
            jdbc.update("delete from order_items where id=?", item);
            jdbc.update("delete from orders where id=?", orderId);
            products.delete(p.id(), version(p.id())); categories.delete(p.category().id());
        }
    }

    @Test @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void concurrentImageUploadsWithSameVersionAcceptOnlyOne() throws Exception {
        var p = draft(); var pool = Executors.newFixedThreadPool(2); var gate = new CountDownLatch(1);
        try {
            Callable<String> submit = () -> {
                gate.await(5, TimeUnit.SECONDS);
                try { images.upload(p.id(), 0, null, "Ảnh", png()); return "CREATED"; }
                catch (CatalogException ex) { return ex.getCode(); }
            };
            var first = pool.submit(submit); var second = pool.submit(submit); gate.countDown();
            assertThat(List.of(first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder("CREATED", "STALE_VERSION");
            assertThat(images.list(p.id()).images()).singleElement().satisfies(i -> assertThat(i.primaryImage()).isTrue());
        } finally {
            pool.shutdownNow(); products.delete(p.id(), version(p.id())); categories.delete(p.category().id());
        }
    }

    @Test void imageMutationsRequireAdminAndCsrf() throws Exception {
        mvc.perform(multipart("/api/v1/admin/products/1/images").file(png()).param("productVersion", "0").with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(multipart("/api/v1/admin/products/1/images").file(png()).param("productVersion", "0").with(user("a").roles("ADMIN"))).andExpect(status().isForbidden());
        mvc.perform(multipart("/api/v1/admin/products/1/images").file(png()).param("productVersion", "0").with(user(new Customer(501))).with(csrf())).andExpect(status().isForbidden());
    }

    @Test void validCompletedPurchaseCanReviewOnceAndSummaryUpdates() throws Exception {
        var p = active(); long item = purchase(p, 501, "COMPLETED");
        review(p, item, 501, 5, "Đi vừa chân").andExpect(status().isCreated()).andExpect(jsonPath("$.verifiedPurchase").value(true));
        mvc.perform(get("/api/v1/products/{id}/reviews", p.id())).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.items[0].customerId").doesNotExist());
        getDetail(p, null, null).andExpect(jsonPath("$.reviews.count").value(1)).andExpect(jsonPath("$.reviews.averageRating").value(5.0));
        review(p, item, 501, 4, "Lần hai").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DUPLICATE_REVIEW"));
    }

    @Test void reviewRejectsWrongOwnerAndWrongProduct() throws Exception {
        var p = active(); long item = purchase(p, 502, "COMPLETED");
        review(p, item, 501, 5, "Sai khách").andExpect(status().isNotFound());
    }

    @Test void reviewRejectsOrderItemFromAnotherProduct() throws Exception {
        var p = active(); var other = active(); long item = purchase(other, 501, "COMPLETED");
        review(p, item, 501, 5, "Sai sản phẩm").andExpect(status().isNotFound());
    }

    @Test void reviewRejectsIncompleteOrder() throws Exception {
        var p = active(); long item = purchase(p, 501, "DELIVERING");
        review(p, item, 501, 5, "Chưa hoàn thành").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ORDER_NOT_COMPLETED"));
    }

    @Test void reviewValidatesStarsAndContentAtHttpBoundary() throws Exception {
        var p = active();
        review(p, 1, 501, 6, "Quá 5 sao").andExpect(status().isBadRequest());
        review(p, 1, 501, 0, "Không có sao").andExpect(status().isBadRequest());
        review(p, 1, 501, 5, "  ").andExpect(status().isBadRequest());
        review(p, 1, 501, 5, "x".repeat(2001)).andExpect(status().isBadRequest());
    }

    @Test void reviewCannotForgeUserIdAndRequiresCustomerRoleAndCsrf() throws Exception {
        var request = post("/api/v1/products/1/reviews").contentType(MediaType.APPLICATION_JSON).content("{\"orderItemId\":1,\"rating\":5,\"content\":\"abc\",\"customerId\":502}");
        mvc.perform(request.with(user(new Customer(501))).with(csrf())).andExpect(status().isBadRequest());
        mvc.perform(post("/api/v1/products/1/reviews").with(user("a").roles("ADMIN")).with(csrf())).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/products/1/reviews").with(user(new Customer(501)))).andExpect(status().isForbidden());
    }

    @Test void plainUsernameCannotSupplyTrustedCustomerId() throws Exception {
        var p = active();
        mvc.perform(post("/api/v1/products/{id}/reviews", p.id()).with(user("501").roles("CUSTOMER")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"orderItemId\":1,\"rating\":5,\"content\":\"abc\"}"))
                .andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.code").value("CUSTOMER_IDENTITY_UNAVAILABLE"));
    }

    @Test void devBasicCustomerKeepsTrustedIdAcrossRequests() throws Exception {
        var p = active(); long item = purchase(p, 501, "COMPLETED");
        String body = "{\"orderItemId\":" + item + ",\"rating\":5,\"content\":\"Rất vừa\"}";
        mvc.perform(post("/api/v1/products/{id}/reviews", p.id()).with(httpBasic("customer", "customer-test-only")).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isCreated());
        mvc.perform(get("/api/v1/auth/csrf").with(httpBasic("customer", "customer-test-only"))).andExpect(status().isOk());
        mvc.perform(get("/api/v1/admin/pages").with(httpBasic("admin", "category-test-only"))).andExpect(status().isOk());
        mvc.perform(get("/api/v1/admin/pages").with(httpBasic("admin", "category-test-only"))).andExpect(status().isOk());
    }

    @Test void seededSupportPagesAreDraftUntilGroupPublishes() throws Exception {
        mvc.perform(get("/api/v1/pages/size-guide")).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/admin/pages/size-guide").with(user("a").roles("ADMIN"))).andExpect(status().isOk()).andExpect(jsonPath("$.published").value(false));
    }

    @Test void pageCreatePublishUpdateAndUnpublishWithVersionChecks() throws Exception {
        String slug = unique();
        var input = new ContentPageDtos.PageInput(null, "Bảng size nhóm", "Nội dung nhóm đã chốt", true);
        var result = mvc.perform(put("/api/v1/admin/pages/{slug}", slug).with(user("a").roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(input)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(0)).andReturn();
        mvc.perform(get("/api/v1/pages/{slug}", slug)).andExpect(status().isOk()).andExpect(jsonPath("$.body").value(input.body()));
        pages.save(slug, new ContentPageDtos.PageInput(0L, input.title(), input.body(), false));
        mvc.perform(get("/api/v1/pages/{slug}", slug)).andExpect(status().isNotFound());
        mvc.perform(put("/api/v1/admin/pages/{slug}", slug).with(user("a").roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(new ContentPageDtos.PageInput(0L, "Cũ", "Nội dung cũ", true))))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("STALE_VERSION"));
    }
}
