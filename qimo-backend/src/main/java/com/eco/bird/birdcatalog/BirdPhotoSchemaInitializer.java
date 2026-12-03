package com.eco.bird.birdcatalog;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Order(1)
@Component
@RequiredArgsConstructor
public class BirdPhotoSchemaInitializer implements ApplicationRunner {
    private final JdbcTemplate jdbc;

    @Override
    public void run(ApplicationArguments args) {
        try {
            jdbc.execute("""
                    CREATE TABLE IF NOT EXISTS bird_photo (
                      id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
                      species_id INT UNSIGNED NOT NULL,
                      uploaded_by INT UNSIGNED NULL,
                      source_type VARCHAR(24) NOT NULL DEFAULT 'OFFICIAL',
                      source_observation_id BIGINT UNSIGNED NULL,
                      image_url VARCHAR(255) NOT NULL,
                      thumbnail_url VARCHAR(255) NOT NULL DEFAULT '',
                      caption VARCHAR(300) NOT NULL DEFAULT '',
                      photographer VARCHAR(80) NOT NULL DEFAULT '',
                      observed_at DATE NULL,
                      location VARCHAR(128) NOT NULL DEFAULT '',
                      visibility VARCHAR(16) NOT NULL DEFAULT 'PUBLIC',
                      review_status VARCHAR(16) NOT NULL DEFAULT 'APPROVED',
                      is_cover TINYINT(1) NOT NULL DEFAULT 0,
                      sort_order INT NOT NULL DEFAULT 0,
                      width INT NOT NULL DEFAULT 0,
                      height INT NOT NULL DEFAULT 0,
                      file_size BIGINT UNSIGNED NOT NULL DEFAULT 0,
                      created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                      updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
                        ON UPDATE CURRENT_TIMESTAMP,
                      UNIQUE KEY uk_bird_photo_url (species_id, image_url),
                      KEY idx_bird_photo_gallery
                        (species_id, visibility, review_status, is_cover, sort_order, created_at),
                      KEY idx_bird_photo_review (review_status, created_at),
                      KEY idx_bird_photo_uploader (uploaded_by, created_at),
                      CONSTRAINT fk_bird_photo_species FOREIGN KEY (species_id)
                        REFERENCES bird_species(id) ON DELETE CASCADE,
                      CONSTRAINT fk_bird_photo_user FOREIGN KEY (uploaded_by)
                        REFERENCES users(id) ON DELETE SET NULL,
                      CONSTRAINT fk_bird_photo_observation FOREIGN KEY (source_observation_id)
                        REFERENCES bird_observations(id) ON DELETE CASCADE
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                    """);
            jdbc.update("""
                    INSERT INTO bird_photo
                      (species_id, source_type, image_url, thumbnail_url, caption,
                       visibility, review_status, is_cover, sort_order)
                    SELECT s.id, 'OFFICIAL', s.image_url, s.image_url,
                           CONCAT(s.common_name, '图鉴主图'),
                           'PUBLIC', 'APPROVED', 0, 0
                    FROM bird_species s
                    WHERE s.image_url <> ''
                    ON DUPLICATE KEY UPDATE
                      thumbnail_url = VALUES(thumbnail_url),
                      caption = CASE
                        WHEN bird_photo.caption = '' THEN VALUES(caption)
                        ELSE bird_photo.caption
                      END
                    """);
            jdbc.update("""
                    UPDATE bird_photo p
                    JOIN (
                      SELECT species_id, MIN(id) AS first_id
                      FROM bird_photo
                      WHERE visibility = 'PUBLIC'
                        AND review_status = 'APPROVED'
                      GROUP BY species_id
                      HAVING SUM(is_cover) = 0
                    ) missing_cover ON missing_cover.first_id = p.id
                    SET p.is_cover = 1
                    """);
            log.info("Bird photo gallery schema is ready");
        } catch (Exception exception) {
            log.warn("Bird photo gallery initialization skipped: {}", exception.getMessage());
        }
    }
}
