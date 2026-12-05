package com.eco.bird.auth.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.EncodedResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;

@Slf4j
@Order(-1)
@Component
@RequiredArgsConstructor
public class AuthSchemaInitializer implements ApplicationRunner {
    private final DataSource dataSource;
    private final JdbcTemplate jdbc;

    @Override
    public void run(ApplicationArguments args) {
        try (Connection connection = dataSource.getConnection()) {
            migrateUsers();
            ScriptUtils.executeSqlScript(
                    connection,
                    new EncodedResource(new ClassPathResource("auth.sql"), StandardCharsets.UTF_8));
            log.info("Authentication schema is ready");
        } catch (Exception exception) {
            log.warn("Authentication schema initialization skipped: {}", exception.getMessage());
        }
    }

    private void migrateUsers() {
        ensureColumn("users", "email",
                "ALTER TABLE users ADD COLUMN email VARCHAR(254) NULL AFTER password");
        ensureColumn("users", "status",
                "ALTER TABLE users ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' AFTER email");
        ensureColumn("users", "last_login_time",
                "ALTER TABLE users ADD COLUMN last_login_time TIMESTAMP NULL AFTER updated_at");
        ensureColumn("users", "password_changed_at",
                "ALTER TABLE users ADD COLUMN password_changed_at TIMESTAMP NULL AFTER last_login_time");
        ensureIndex("users", "uk_users_email",
                "CREATE UNIQUE INDEX uk_users_email ON users (email)");
        jdbc.update("UPDATE users SET status = 'ACTIVE' WHERE status IS NULL OR status = ''");
    }

    private void ensureColumn(String table, String column, String alterSql) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM information_schema.COLUMNS
                WHERE TABLE_SCHEMA = DATABASE()
                  AND TABLE_NAME = ? AND COLUMN_NAME = ?
                """, Integer.class, table, column);
        if (count == null || count == 0) {
            jdbc.execute(alterSql);
        }
    }

    private void ensureIndex(String table, String index, String createSql) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM information_schema.STATISTICS
                WHERE TABLE_SCHEMA = DATABASE()
                  AND TABLE_NAME = ? AND INDEX_NAME = ?
                """, Integer.class, table, index);
        if (count == null || count == 0) {
            jdbc.execute(createSql);
        }
    }
}
