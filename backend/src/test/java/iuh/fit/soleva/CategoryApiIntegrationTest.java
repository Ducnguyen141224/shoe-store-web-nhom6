package iuh.fit.soleva;

import com.fasterxml.jackson.databind.ObjectMapper;
import iuh.fit.soleva.core.dto.CategoryRequest;
import iuh.fit.soleva.core.entity.Category;
import iuh.fit.soleva.core.entity.Product;
import iuh.fit.soleva.core.repository.CategoryRepository;
import iuh.fit.soleva.core.repository.ProductRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;
import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@TestPropertySource(properties = "APP_DEV_ADMIN_PASSWORD=category-test-only")
@EnabledIfEnvironmentVariable(named = "CATEGORY_TEST_DB_URL", matches = "jdbc:mariadb:.*")
@Transactional
class CategoryApiIntegrationTest {

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry properties) {
        String url = System.getenv("CATEGORY_TEST_DB_URL");
        if (!url.matches("jdbc:mariadb://[^/]+/[^?;]*_test(?:[?;].*)?")) {
            throw new IllegalArgumentException("Test database name must end with _test");
        }
        properties.add("spring.datasource.url", () -> url);
        properties.add("spring.datasource.username", () -> System.getenv("CATEGORY_TEST_DB_USERNAME"));
        properties.add("spring.datasource.password", () -> System.getenv("CATEGORY_TEST_DB_PASSWORD"));
        properties.add("app.catalog.storage-root", () -> java.nio.file.Path.of("target", "catalog-test-uploads").toAbsolutePath().toString());
    }

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired CategoryRepository repository;
    @Autowired ProductRepository products;

    private String unique() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    private Category category(String code, boolean active) {
        var category = new Category();
        category.setCode(code);
        category.setName("Giày " + code);
        category.setSlug(unique());
        category.setActive(active);
        return repository.saveAndFlush(category);
    }

    @Test
    void createReadUpdateHideShowDeleteRoundTrip() throws Exception {
        String code = unique();
        var request = new CategoryRequest(code, "Giày chạy bộ", code, "Mô tả", true);
        var created = mvc.perform(post("/api/v1/admin/categories").with(user("a").roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(code.toUpperCase()))
                .andReturn();
        long id = json.readTree(created.getResponse().getContentAsString()).get("id").asLong();

        mvc.perform(get("/api/v1/categories/{id}", id)).andExpect(status().isOk());
        var updated = new CategoryRequest(code, "Tên đã sửa", code, null, true);
        mvc.perform(put("/api/v1/admin/categories/{id}", id).with(user("a").roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(updated)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Tên đã sửa"));
        mvc.perform(patch("/api/v1/admin/categories/{id}/status", id).with(user("a").roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"active\":false}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.active").value(false));
        mvc.perform(patch("/api/v1/admin/categories/{id}/status", id).with(user("a").roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"active\":true}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.active").value(true));
        mvc.perform(delete("/api/v1/admin/categories/{id}", id).with(user("a").roles("ADMIN")).with(csrf()))
                .andExpect(status().isNoContent());
        assertThat(repository.findById(id)).isEmpty();
    }

    @Test
    void publicSearchOnlyReturnsVisibleCategoriesAndMatchesCode() throws Exception {
        String prefix = unique();
        category(prefix + "-A", true);
        category(prefix + "-B", false);

        mvc.perform(get("/api/v1/categories").param("q", prefix))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(get("/api/v1/admin/categories").with(user("a").roles("ADMIN")).param("q", prefix))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(2));
        mvc.perform(get("/api/v1/admin/categories").with(user("a").roles("ADMIN")).param("q", prefix).param("active", "false"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].active").value(false));
    }

    @Test
    void hiddenCategoryCannotBeReadThroughPublicEndpoint() throws Exception {
        var hidden = category(unique(), false);
        mvc.perform(get("/api/v1/categories/{id}", hidden.getId()))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("CATEGORY_NOT_FOUND"));
    }

    @Test
    void missingCategoryReturns404() throws Exception {
        mvc.perform(get("/api/v1/categories/{id}", Long.MAX_VALUE))
                .andExpect(status().isNotFound());
    }

    @Test
    void duplicateCodeIsRejectedIgnoringCase() throws Exception {
        String code = unique().toUpperCase();
        category(code, true);
        var request = new CategoryRequest(code.toLowerCase(), "Khác", unique(), null, true);
        mvc.perform(post("/api/v1/admin/categories").with(user("a").roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(request)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DUPLICATE_CODE"));
    }

    @Test
    void duplicateSlugIsRejected() throws Exception {
        var existing = category(unique(), true);
        var request = new CategoryRequest(unique(), "Khác", existing.getSlug(), null, true);
        mvc.perform(post("/api/v1/admin/categories").with(user("a").roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(request)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DUPLICATE_SLUG"));
    }

    @Test
    void databaseUniqueConstraintAlsoRejectsDuplicateCodes() {
        String code = unique();
        category(code, true);
        assertThatThrownBy(() -> category(code.toUpperCase(), true))
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
    }

    @Test
    void visibleProductReferencePreventsDeletingCategory() throws Exception {
        assertReferenceBlocksDeletion(true);
    }

    @Test
    void hiddenProductReferenceAlsoPreventsDeletingCategory() throws Exception {
        assertReferenceBlocksDeletion(false);
    }

    private void assertReferenceBlocksDeletion(boolean productActive) throws Exception {
        var category = category(unique(), true);
        var product = new Product();
        product.setCategory(category);
        product.setCode(unique());
        product.setName("Giày có tham chiếu danh mục");
        product.setSlug(unique());
        product.setDescription("Sản phẩm kiểm tra khóa ngoại thật");
        product.setMaterial("Vải");
        product.setGender(Product.Gender.UNISEX);
        product.setPrice(new BigDecimal("500000"));
        product.setLifecycleStatus(productActive ? Product.LifecycleStatus.ACTIVE : Product.LifecycleStatus.INACTIVE);
        products.saveAndFlush(product);
        mvc.perform(delete("/api/v1/admin/categories/{id}", category.getId()).with(user("a").roles("ADMIN")).with(csrf()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CATEGORY_IN_USE"));
    }

    @Test
    void paginationHasStableIdOrderAndNoDuplicates() throws Exception {
        String prefix = unique();
        long first = category(prefix + "-A", true).getId();
        long second = category(prefix + "-B", true).getId();
        long third = category(prefix + "-C", true).getId();
        mvc.perform(get("/api/v1/categories").param("q", prefix).param("size", "2").param("page", "0"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.items[0].id").value(first)).andExpect(jsonPath("$.items[1].id").value(second));
        mvc.perform(get("/api/v1/categories").param("q", prefix).param("size", "2").param("page", "1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].id").value(third));
    }

    @Test
    void searchTreatsSqlWildcardsAsLiteralText() throws Exception {
        var special = category(unique(), true);
        special.setName("Giày 50%_" + unique());
        repository.flush();
        mvc.perform(get("/api/v1/categories").param("q", "50%_"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void emptySearchReturnsAnEmptyPage() throws Exception {
        mvc.perform(get("/api/v1/categories").param("q", unique()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(0));
    }

    @Test
    void rejectsInvalidBodyAndPagination() throws Exception {
        mvc.perform(post("/api/v1/admin/categories").with(user("a").roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.name").exists());
        mvc.perform(get("/api/v1/categories?size=101")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/categories?page=-1")).andExpect(status().isBadRequest());
    }

    @Test
    void adminEndpointsRequireAuthenticationAndAdminRole() throws Exception {
        mvc.perform(get("/api/v1/admin/categories")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/admin/categories").with(user("c").roles("CUSTOMER")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/admin/categories").with(httpBasic("admin", "category-test-only")))
                .andExpect(status().isOk());
    }

    @Test
    void csrfTokenWorksWithTheSameSessionAndRealBasicAuthentication() throws Exception {
        var csrfResult = mvc.perform(get("/api/v1/auth/csrf")).andExpect(status().isOk()).andReturn();
        var token = json.readTree(csrfResult.getResponse().getContentAsString());
        var session = (MockHttpSession) csrfResult.getRequest().getSession(false);
        String code = unique();
        var request = new CategoryRequest(code, "Giày demo", code, null, true);

        mvc.perform(post("/api/v1/admin/categories").session(session).with(httpBasic("admin", "category-test-only"))
                        .header(token.get("headerName").asText(), token.get("token").asText())
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(request)))
                .andExpect(status().isCreated());
    }

    @Test
    void mutationWithoutCsrfIsRejected() throws Exception {
        mvc.perform(post("/api/v1/admin/categories").with(user("a").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
    }
}
