package com.eco.bird.ai;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AiCatalogService {
    private final BirdAiService birdAiService;
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    @Transactional
    public Map<String, Object> syncFromSidecar() {
        List<AiClassRecord> records = birdAiService.fetchClassCatalog();
        if (records.isEmpty()) {
            throw new AiServiceException("AI 类别目录为空");
        }
        String sql = """
                INSERT INTO ai_class_catalog (
                  class_index, class_name, scientific_name, common_name,
                  english_name, order_name, family_name, aliases, synced_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP)
                ON DUPLICATE KEY UPDATE
                  class_index = VALUES(class_index),
                  class_name = VALUES(class_name),
                  scientific_name = VALUES(scientific_name),
                  common_name = VALUES(common_name),
                  english_name = VALUES(english_name),
                  order_name = VALUES(order_name),
                  family_name = VALUES(family_name),
                  aliases = VALUES(aliases),
                  synced_at = CURRENT_TIMESTAMP
                """;
        List<Object[]> arguments = new ArrayList<>();
        for (AiClassRecord record : records) {
            arguments.add(new Object[]{
                    record.classIndex(),
                    record.className(),
                    record.scientificName(),
                    record.commonName(),
                    record.englishName(),
                    record.orderName(),
                    record.familyName(),
                    aliases(record.aliases())
            });
        }
        jdbc.batchUpdate(sql, arguments);
        jdbc.update("""
                UPDATE ai_class_catalog c
                LEFT JOIN bird_species s
                  ON LOWER(REPLACE(s.scientific_name, ' ', '_'))
                   = LOWER(REPLACE(c.scientific_name, ' ', '_'))
                 AND s.enabled = 1
                SET c.matched_species_id = s.id,
                    c.review_status = CASE
                      WHEN s.id IS NOT NULL AND c.review_status = 'IMPORTED' THEN 'IMPORTED'
                      WHEN s.id IS NOT NULL THEN 'MATCHED'
                      WHEN c.review_status = 'IGNORED' THEN 'IGNORED'
                      ELSE 'PENDING'
                    END
                """);
        return stats();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> stats() {
        return jdbc.queryForObject("""
                SELECT COUNT(*) AS total,
                       SUM(CASE WHEN matched_species_id IS NOT NULL THEN 1 ELSE 0 END) AS matched,
                       COUNT(DISTINCT family_name) AS families,
                       COUNT(DISTINCT order_name) AS orders,
                       SUM(CASE WHEN review_status = 'PENDING' THEN 1 ELSE 0 END) AS pending,
                       SUM(CASE WHEN review_status = 'IGNORED' THEN 1 ELSE 0 END) AS ignored,
                       SUM(CASE WHEN review_status = 'IMPORTED' THEN 1 ELSE 0 END) AS imported,
                       MAX(synced_at) AS syncedAt
                FROM ai_class_catalog
                """, (rs, rowNum) -> {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("total", rs.getInt("total"));
            result.put("matched", rs.getInt("matched"));
            result.put("unmatched", Math.max(0, rs.getInt("total") - rs.getInt("matched")));
            result.put("families", rs.getInt("families"));
            result.put("orders", rs.getInt("orders"));
            result.put("pending", rs.getInt("pending"));
            result.put("ignored", rs.getInt("ignored"));
            result.put("imported", rs.getInt("imported"));
            result.put("syncedAt", rs.getTimestamp("syncedAt"));
            return result;
        });
    }

    private String aliases(List<String> aliases) {
        try {
            return objectMapper.writeValueAsString(aliases == null ? List.of() : aliases);
        } catch (JsonProcessingException exception) {
            return "[]";
        }
    }
}
