package iuh.fit.soleva;

import iuh.fit.soleva.core.repository.ProductCodeRepository;
import iuh.fit.soleva.core.service.ProductCodeService;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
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

    @BeforeAll void setup() {
        var source = new DriverManagerDataSource(System.getProperty("soleva.code.test.url"),
                System.getProperty("soleva.code.test.user","root"), System.getenv().getOrDefault("SOLEVA_TEST_PASSWORD",""));
        jdbc = new JdbcTemplate(source);
        assertThat(jdbc.queryForObject("SELECT DATABASE()",String.class)).matches("soleva_code_test_[a-f0-9]{10}");
        jdbc.execute("CREATE TABLE IF NOT EXISTS products (id BIGINT AUTO_INCREMENT PRIMARY KEY, code VARCHAR(64) NOT NULL UNIQUE) ENGINE=InnoDB");
        jdbc.execute("DROP TABLE IF EXISTS catalog_code_sequences");
        new ResourceDatabasePopulator(new ClassPathResource("db/migration/V16__catalog_code_sequences.sql")).execute(source);
        tx = new TransactionTemplate(new DataSourceTransactionManager(source));
        service = new ProductCodeService(new ProductCodeRepository(jdbc));
    }

    @BeforeEach void reset() {
        jdbc.update("DELETE FROM products");
        jdbc.update("UPDATE catalog_code_sequences SET last_value=0 WHERE sequence_name='product'");
    }

    String reserve() { return tx.execute(status -> service.reserve().code()); }

    @Test void migrationStartsSequenceWithoutCreatingDraftProducts() {
        assertThat(reserve()).isEqualTo("SVL-000001");
        assertThat(reserve()).isEqualTo("SVL-000002");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM products",Integer.class)).isZero();
    }

    @Test void respectsOldCodesAndIgnoresUnrelatedCodeFormats() {
        jdbc.update("INSERT INTO products(code) VALUES ('SVL-050'),('SVL-000007'),('CUSTOM-900'),('SVL-TEXT')");
        assertThat(reserve()).isEqualTo("SVL-000051");
        jdbc.update("INSERT INTO products(code) VALUES ('SVL-000999')");
        assertThat(reserve()).isEqualTo("SVL-001000");
    }

    @Test void deletingAProductDoesNotReuseItsReservedNumber() {
        String code=reserve();
        jdbc.update("INSERT INTO products(code) VALUES (?)",code);
        jdbc.update("DELETE FROM products WHERE code=?",code);
        assertThat(reserve()).isEqualTo("SVL-000002");
    }

    @Test void applyingUpgradeAgainDoesNotResetReservedNumbers() {
        assertThat(reserve()).isEqualTo("SVL-000001");
        new ResourceDatabasePopulator(new ClassPathResource("db/migration/V16__catalog_code_sequences.sql")).execute(jdbc.getDataSource());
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
