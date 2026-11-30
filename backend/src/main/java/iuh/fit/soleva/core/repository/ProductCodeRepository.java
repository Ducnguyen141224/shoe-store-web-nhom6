package iuh.fit.soleva.core.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class ProductCodeRepository {
    private final JdbcTemplate jdbc;

    public long lockLastValue() {
        return jdbc.queryForObject("SELECT last_value FROM catalog_code_sequences WHERE sequence_name='product' FOR UPDATE", Long.class);
    }

    public long highestProductNumber() {
        return jdbc.queryForObject("""
                SELECT COALESCE(MAX(CAST(SUBSTRING(code,5) AS UNSIGNED)),0)
                FROM products WHERE code REGEXP '^SVL-[0-9]{1,12}$'
                """, Long.class);
    }

    public void saveLastValue(long value) {
        jdbc.update("UPDATE catalog_code_sequences SET last_value=? WHERE sequence_name='product'", value);
    }
}
