package com.eco.bird.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * 社区日记评论表：贴吧式讨论需要“评论 + 楼中楼回复”。
 * 用 CREATE TABLE IF NOT EXISTS 保证老库升级也能跑起来。
 */
@Slf4j
@Order(1)
@Component
@RequiredArgsConstructor
public class SocialSchemaInitializer implements ApplicationRunner {

    private final JdbcTemplate jdbc;

    @Override
    public void run(ApplicationArguments args) {
        try {
            jdbc.execute("""
                    CREATE TABLE IF NOT EXISTS diary_comment (
                      id INT AUTO_INCREMENT PRIMARY KEY,
                      diary_id INT NOT NULL,
                      user_id INT NOT NULL,
                      parent_id INT DEFAULT NULL,
                      content VARCHAR(800) NOT NULL,
                      created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
                      KEY idx_diary_comment_diary (diary_id, created_at),
                      KEY idx_diary_comment_parent (parent_id),
                      CONSTRAINT fk_diary_comment_diary FOREIGN KEY (diary_id) REFERENCES diary (id) ON DELETE CASCADE,
                      CONSTRAINT fk_diary_comment_user FOREIGN KEY (user_id) REFERENCES user (id) ON DELETE CASCADE
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                    """);
        } catch (Exception error) {
            // 表已存在但缺外键、或方言不支持时，退化成不带约束的建表
            log.warn("diary_comment 建表失败，尝试简化：{}", error.getMessage());
            try {
                jdbc.execute("""
                        CREATE TABLE IF NOT EXISTS diary_comment (
                          id INT AUTO_INCREMENT PRIMARY KEY,
                          diary_id INT NOT NULL,
                          user_id INT NOT NULL,
                          parent_id INT DEFAULT NULL,
                          content VARCHAR(800) NOT NULL,
                          created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
                          KEY idx_diary_comment_diary (diary_id, created_at)
                        ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
                        """);
            } catch (Exception second) {
                log.error("diary_comment 建表仍失败：{}", second.getMessage());
            }
        }
        ensureImageColumn("diary_comment");
        ensureImageColumn("comments");
    }

    /** 老库升级：评论配图列不存在时补上，避免用户第一次带图就 500。 */
    private void ensureImageColumn(String table) {
        try {
            Integer exists = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM information_schema.columns "
                            + "WHERE table_schema = DATABASE() AND table_name = ? AND column_name = 'image_url'",
                    Integer.class, table);
            if (exists != null && exists > 0) {
                return;
            }
            jdbc.execute("ALTER TABLE " + table + " ADD COLUMN image_url VARCHAR(255) DEFAULT NULL");
            log.info("{} 已补上 image_url 列", table);
        } catch (Exception error) {
            log.warn("{} 补 image_url 列失败：{}", table, error.getMessage());
        }
    }
}
