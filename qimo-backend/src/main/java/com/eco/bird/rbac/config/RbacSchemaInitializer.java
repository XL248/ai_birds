package com.eco.bird.rbac.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;

@Slf4j
@Order(0)
@Component
@RequiredArgsConstructor
public class RbacSchemaInitializer implements ApplicationRunner {
    private final DataSource dataSource;

    @Override
    public void run(ApplicationArguments args) {
        try (Connection connection = dataSource.getConnection()) {
            ScriptUtils.executeSqlScript(connection, new ClassPathResource("rbac.sql"));
            log.info("RBAC schema and baseline data are ready");
        } catch (Exception exception) {
            // Keep the health endpoint available when the database is offline.
            log.warn("RBAC initialization skipped: {}", exception.getMessage());
        }
    }
}
