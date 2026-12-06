package com.eco.bird.rbac.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.EncodedResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;

@Slf4j
@Order(0)
@Component
@RequiredArgsConstructor
public class RbacSchemaInitializer implements ApplicationRunner {
    private final DataSource dataSource;
    private final JdbcTemplate jdbc;

    @Override
    public void run(ApplicationArguments args) {
        try (Connection connection = dataSource.getConnection()) {
            ScriptUtils.executeSqlScript(
                    connection,
                    new EncodedResource(new ClassPathResource("rbac.sql"), StandardCharsets.UTF_8));
            migrateFlexibleRbac();
            migrateAdvancedRbac();
            ScriptUtils.executeSqlScript(
                    connection,
                    new EncodedResource(new ClassPathResource("rbac_advanced.sql"), StandardCharsets.UTF_8));
            jdbc.update("""
                    INSERT IGNORE INTO sys_role_permission (role_id, permission_id)
                    SELECT r.id, p.id
                    FROM sys_role r CROSS JOIN sys_permission p
                    WHERE r.root_role = 1
                    """);
            log.info("RBAC schema and baseline data are ready");
        } catch (Exception exception) {
            // Keep the health endpoint available when the database is offline.
            log.warn("RBAC initialization skipped: {}", exception.getMessage());
        }
    }

    private void migrateAdvancedRbac() {
        ensureColumn("sys_role", "status",
                "ALTER TABLE sys_role ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' AFTER default_role");
        ensureColumn("sys_role", "data_scope",
                "ALTER TABLE sys_role ADD COLUMN data_scope VARCHAR(30) NOT NULL DEFAULT 'SELF' AFTER status");
        ensureColumn("sys_permission", "status",
                "ALTER TABLE sys_permission ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' AFTER built_in");
        ensureColumn("sys_permission", "risk_level",
                "ALTER TABLE sys_permission ADD COLUMN risk_level VARCHAR(20) NOT NULL DEFAULT 'LOW' AFTER status");
        jdbc.update("UPDATE sys_role SET status = 'ACTIVE' WHERE status IS NULL OR status = ''");
        jdbc.update("UPDATE sys_permission SET status = 'ACTIVE' WHERE status IS NULL OR status = ''");
        jdbc.update("""
                UPDATE sys_permission SET risk_level = 'HIGH'
                WHERE code = 'admin.rbac.manage'
                """);
        jdbc.update("""
                UPDATE sys_permission SET risk_level = 'MEDIUM'
                WHERE code IN ('admin.console.access', 'bird.catalog.manage')
                """);
    }

    private void migrateFlexibleRbac() {
        ensureColumn("sys_role", "root_role",
                "ALTER TABLE sys_role ADD COLUMN root_role TINYINT(1) NOT NULL DEFAULT 0 AFTER built_in");
        ensureColumn("sys_role", "default_role",
                "ALTER TABLE sys_role ADD COLUMN default_role TINYINT(1) NOT NULL DEFAULT 0 AFTER root_role");
        ensureColumn("sys_permission", "built_in",
                "ALTER TABLE sys_permission ADD COLUMN built_in TINYINT(1) NOT NULL DEFAULT 0 AFTER sort_order");

        jdbc.update("""
                UPDATE sys_permission
                SET built_in = 1
                WHERE code IN (
                  'user.profile.read','user.profile.update','user.password.update',
                  'social.checkin.read','social.checkin','social.favorite.read','social.favorite',
                  'social.comment.create','social.diary.create','social.achievements.read',
                  'ai.identify','ai.chat','bird.catalog.manage','admin.console.access',
                  'admin.user.read','admin.rbac.manage'
                )
                """);
        jdbc.update("""
                UPDATE sys_role SET root_role = 1
                WHERE code = 'SUPER_ADMIN'
                  AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role WHERE root_role = 1) root_rows)
                """);
        jdbc.update("""
                UPDATE sys_role SET default_role = 1
                WHERE code = 'USER'
                  AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role WHERE default_role = 1) default_rows)
                """);
        jdbc.update("""
                INSERT IGNORE INTO sys_role_permission (role_id, permission_id)
                SELECT r.id, p.id
                FROM sys_role r CROSS JOIN sys_permission p
                WHERE r.root_role = 1
                """);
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
}
