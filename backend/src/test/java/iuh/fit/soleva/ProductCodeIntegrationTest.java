package iuh.fit.soleva;

import iuh.fit.soleva.core.repository.ProductCodeRepository;
import iuh.fit.soleva.core.service.ProductCodeService;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;
import java.util.ArrayList;
import java.util.concurrent.*;
import static org.assertj.core.api.Assertions.assertThat;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@EnabledIfSystemProperty(named="soleva.code.test.url", matches="jdbc:mariadb://[^/]+/soleva_code_test_[a-f0-9]{10}(?:\\?.*)?")
class ProductCodeIntegrationTest {
    JdbcTemplate jdbc;
    TransactionTemplate tx;
    ProductCodeService service;
    long categoryId;

    @BeforeAll void setup() {
        var source = new DriverManagerDataSource(System.getProperty("soleva.code.test.url"),
                System.getProperty("soleva.code.test.user","root"), System.getenv().getOrDefault("SOLEVA_TEST_PASSWORD",""));
        jdbc = new JdbcTemplate(source);
        assertThat(jdbc.queryForObject("SELECT DATABASE()",String.class)).matches("soleva_code_test_[a-f0-9]{10}");
        jdbc.update("""
                INSERT INTO categories(code, slug, name) VALUES ('PRODUCT-CODE-TEST', 'product-code-test', 'Product code test')
                ON DUPLICATE KEY UPDATE code=VALUES(code)""");
        categoryId = jdbc.queryForObject("SELECT id FROM categories WHERE code='PRODUCT-CODE-TEST'", Long.class);
        initializeSequence();
        tx = new TransactionTemplate(new DataSourceTransactionManager(source));
        service = new ProductCodeService(new ProductCodeRepository(jdbc));
    }

    private void initializeSequence() {
        jdbc.execute("""
                INSERT INTO catalog_code_sequences(sequence_name, last_value) VALUES ('product', 0)
                ON DUPLICATE KEY UPDATE sequence_name=VALUES(sequence_name)""");
    }

    private void insertProduct(String code) {
        jdbc.update("INSERT INTO products(category_id, code, slug, name) VALUES (?, ?, ?, ?)",
                categoryId, code, code.toLowerCase(java.util.Locale.ROOT), code);
    }

    @BeforeEach void reset() {
        jdbc.update("DELETE FROM products");
        jdbc.update("UPDATE catalog_code_sequences SET last_value=0 WHERE sequence_name='product'");
    }

    String reserve() { return tx.execute(status -> service.reserve().code()); }

    @Test void seedStartsSequenceWithoutCreatingDraftProducts() {
        assertThat(reserve()).isEqualTo("SVL-000001");
        assertThat(reserve()).isEqualTo("SVL-000002");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM products",Integer.class)).isZero();
    }

    @Test void respectsOldCodesAndIgnoresUnrelatedCodeFormats() {
        for (String code : java.util.List.of("SVL-050", "SVL-000007", "CUSTOM-900", "SVL-TEXT")) {
            insertProduct(code);
        }
        assertThat(reserve()).isEqualTo("SVL-000051");
        insertProduct("SVL-000999");
        assertThat(reserve()).isEqualTo("SVL-001000");
    }

    @Test void deletingAProductDoesNotReuseItsReservedNumber() {
        String code=reserve();
        insertProduct(code);
        jdbc.update("DELETE FROM products WHERE code=?",code);
        assertThat(reserve()).isEqualTo("SVL-000002");
    }

    @Test void initializingSequenceAgainDoesNotResetReservedNumbers() {
        assertThat(reserve()).isEqualTo("SVL-000001");
        initializeSequence();
        assertThat(reserve()).isEqualTo("SVL-000002");
    }

    @Test void concurrentAdminsReceiveDifferentIncreasingCodes() throws Exception {
        var pool=Executors.newFixedThreadPool(6);
        try {
            var pending=new ArrayList<Future<String>>();
            for(int i=0;i<30;i++) pending.add(pool.submit(this::reserve));
            var values=new ArrayList<String>();
            for(var request:pending) values.add(request.get(15,TimeUnit.SECONDS));
            assertThat(values).hasSize(30).doesNotHaveDuplicates().contains("SVL-000001","SVL-000030");
            assertThat(reserve()).isEqualTo("SVL-000031");
        } finally { pool.shutdownNow(); }
    }
}
