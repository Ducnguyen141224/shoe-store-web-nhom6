package iuh.fit.soleva.core.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository @RequiredArgsConstructor
public class AccountCartRepository {
    private final JdbcTemplate jdbc;

    public void lockUser(long userId) {
        if (jdbc.queryForList("SELECT id FROM users WHERE id=? FOR UPDATE", Long.class, userId).isEmpty())
            throw new IllegalStateException("Không tìm thấy tài khoản của giỏ hàng.");
    }

    public String find(long userId) {
        var rows = jdbc.queryForList("SELECT state_json FROM account_carts WHERE user_id=?", String.class, userId);
        return rows.isEmpty() ? null : rows.getFirst();
    }

    public void save(long userId, String state, boolean exists) {
        if (exists) jdbc.update("UPDATE account_carts SET state_json=?,updated_at=CURRENT_TIMESTAMP(6) WHERE user_id=?", state, userId);
        else jdbc.update("INSERT INTO account_carts(user_id,state_json) VALUES(?,?)", userId, state);
    }
}
