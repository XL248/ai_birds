package com.eco.bird.admincatalog;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class AiCatalogReviewService {
    private static final int MAX_PAGE_SIZE = 60;
    private static final Set<String> REVIEW_STATUSES = Set.of(
            "PENDING", "IGNORED", "MATCHED", "IMPORTED");
    private static final Map<String, String> ORDER_NAMES = Map.ofEntries(
            Map.entry("accipitriformes", "鹰形目"),
            Map.entry("anseriformes", "雁形目"),
            Map.entry("apodiformes", "雨燕目"),
            Map.entry("bucerotiformes", "犀鸟目"),
            Map.entry("caprimulgiformes", "夜鹰目"),
            Map.entry("charadriiformes", "鸻形目"),
            Map.entry("ciconiiformes", "鹳形目"),
            Map.entry("columbiformes", "鸽形目"),
            Map.entry("coraciiformes", "佛法僧目"),
            Map.entry("cuculiformes", "鹃形目"),
            Map.entry("falconiformes", "隼形目"),
            Map.entry("galliformes", "鸡形目"),
            Map.entry("gaviiformes", "潜鸟目"),
            Map.entry("gruiformes", "鹤形目"),
            Map.entry("otidiformes", "鸨形目"),
            Map.entry("passeriformes", "雀形目"),
            Map.entry("pelecaniformes", "鹈形目"),
            Map.entry("phaethontiformes", "鹲形目"),
            Map.entry("phoenicopteriformes", "红鹳目"),
            Map.entry("piciformes", "啄木鸟目"),
            Map.entry("podicipediformes", "䴙䴘目"),
            Map.entry("procellariiformes", "鹱形目"),
            Map.entry("psittaciformes", "鹦形目"),
            Map.entry("pteroclidiformes", "沙鸡目"),
            Map.entry("strigiformes", "鸮形目"),
            Map.entry("struthioniformes", "鸵鸟目"),
            Map.entry("suliformes", "鲣鸟目"),
            Map.entry("trogoniformes", "咬鹃目"));

    private final NamedParameterJdbcTemplate jdbc;

    @Transactional(readOnly = true)
    public AiCatalogReviewPage list(
            String q,
            String status,
            int page,
            int size) {
        String normalizedStatus = normalizeStatus(status);
        String normalizedQuery = q == null ? "" : q.trim();
        int safePage = Math.max(1, page);
        int safeSize = Math.min(MAX_PAGE_SIZE, Math.max(1, size));
        MapSqlParameterSource parameters = new MapSqlParameterSource()
                .addValue("q", normalizedQuery)
                .addValue("status", normalizedStatus)
                .addValue("limit", safeSize)
                .addValue("offset", (safePage - 1) * safeSize);
        String where = """
                WHERE (:q = '' OR CONCAT_WS(' ', c.common_name, c.scientific_name,
                         c.english_name, c.order_name, c.family_name) LIKE CONCAT('%', :q, '%'))
                  AND (:status = '' OR c.review_status = :status)
                """;
        Long totalValue = jdbc.queryForObject(
                "SELECT COUNT(*) FROM ai_class_catalog c " + where,
                parameters,
                Long.class);
        long total = totalValue == null ? 0 : totalValue;
        List<AiCatalogReviewItem> items = jdbc.query("""
                SELECT c.id, c.class_index, c.common_name, c.scientific_name,
                       c.english_name, c.order_name, c.family_name,
                       c.matched_species_id, c.review_status, c.synced_at
                FROM ai_class_catalog c
                """ + where + """
                ORDER BY FIELD(c.review_status, 'PENDING', 'IGNORED', 'MATCHED', 'IMPORTED'),
                         CASE WHEN c.order_name = '' THEN 1 ELSE 0 END,
                         CASE WHEN c.family_name = '' THEN 1 ELSE 0 END,
                         c.order_name, c.family_name, c.common_name
                LIMIT :limit OFFSET :offset
                """, parameters, (rs, rowNum) -> new AiCatalogReviewItem(
                rs.getInt("id"),
                rs.getInt("class_index"),
                rs.getString("common_name"),
                rs.getString("scientific_name").replace('_', ' '),
                rs.getString("english_name").replace('_', ' '),
                displayOrderName(rs.getString("order_name")),
                rs.getString("family_name"),
                rs.getObject("matched_species_id") != null,
                rs.getObject("matched_species_id") == null
                        ? null
                        : rs.getInt("matched_species_id"),
                rs.getString("review_status"),
                rs.getTimestamp("synced_at") == null
                        ? ""
                        : rs.getTimestamp("synced_at").toLocalDateTime().toString()));
        int totalPages = total == 0
                ? 0
                : (int) Math.ceil(total / (double) safeSize);
        return new AiCatalogReviewPage(
                items, total, safePage, safeSize, totalPages);
    }

    @Transactional
    public AiCatalogReviewResult importSpecies(Integer aiClassId) {
        Candidate candidate = requireCandidate(aiClassId);
        Integer existingId = findSpeciesId(candidate.scientificName());
        if (existingId != null) {
            markMatched(aiClassId, existingId);
            return new AiCatalogReviewResult(
                    existingId,
                    findSpeciesSlug(existingId),
                    "MATCHED",
                    "该物种已在图鉴中，已重新建立映射");
        }

        Integer orderId = ensureOrder(candidate.orderName());
        Integer familyId = ensureFamily(orderId, candidate.familyName());
        String scientificName = candidate.scientificName().replace('_', ' ').trim();
        String commonName = shorten(
                !isBlank(candidate.commonName())
                        ? candidate.commonName()
                        : scientificName,
                64);
        String genusName = scientificName.contains(" ")
                ? scientificName.substring(0, scientificName.indexOf(' '))
                : scientificName;
        String slug = uniqueSlug(slugify(scientificName), candidate.classIndex());
        String displayOrder = displayOrderName(candidate.orderName());
        String displayFamily = isBlank(candidate.familyName())
                ? "未分类科"
                : candidate.familyName();
        String description = commonName + "属于" + displayFamily
                + "，由 AI 类别目录审核收录，后续可继续补充外形、习性和栖息地资料。";
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update("""
                INSERT INTO bird_species
                  (family_id, slug, common_name, scientific_name, english_name,
                   genus_name, aliases, pinyin, pinyin_initials, description,
                   image_url, common_level, residency, protection_level,
                   representative, enabled, search_text)
                VALUES
                  (:familyId, :slug, :commonName, :scientificName, :englishName,
                   :genusName, '', '', '', :description,
                   '', '未标注', '未标注', '待评估',
                   0, 1, :searchText)
                """,
                new MapSqlParameterSource()
                        .addValue("familyId", familyId)
                        .addValue("slug", slug)
                        .addValue("commonName", commonName)
                        .addValue("scientificName", scientificName)
                        .addValue("englishName",
                                shorten(candidate.englishName().replace('_', ' '), 128))
                        .addValue("genusName", shorten(genusName, 64))
                        .addValue("description", description)
                        .addValue("searchText", String.join(" ",
                                commonName, scientificName,
                                displayOrder, displayFamily)),
                keyHolder,
                new String[]{"id"});
        Number key = keyHolder.getKey();
        if (key == null) {
            Integer generatedId = findSpeciesId(scientificName);
            if (generatedId == null) {
                throw new IllegalStateException("图鉴物种创建成功但无法读取主键");
            }
            markMatched(aiClassId, generatedId);
            return new AiCatalogReviewResult(
                    generatedId, slug, "IMPORTED", "AI 类别已收录到鸟类图鉴");
        }
        Integer speciesId = key.intValue();
        markMatched(aiClassId, speciesId);
        return new AiCatalogReviewResult(
                speciesId, slug, "IMPORTED", "AI 类别已收录到鸟类图鉴");
    }

    @Transactional
    public AiCatalogReviewResult ignore(Integer aiClassId, String note) {
        Candidate candidate = requireCandidate(aiClassId);
        if (findSpeciesId(candidate.scientificName()) != null) {
            throw new IllegalArgumentException("该物种已收录，不能标记为忽略");
        }
        jdbc.update("""
                UPDATE ai_class_catalog
                SET review_status = 'IGNORED',
                    reviewed_at = CURRENT_TIMESTAMP,
                    review_note = :note
                WHERE id = :id
                """,
                new MapSqlParameterSource()
                        .addValue("id", aiClassId)
                        .addValue("note", shorten(note == null ? "" : note.trim(), 255)));
        return new AiCatalogReviewResult(
                null, null, "IGNORED", "已忽略该 AI 类别");
    }

    @Transactional
    public AiCatalogReviewResult restore(Integer aiClassId) {
        Candidate candidate = requireCandidate(aiClassId);
        Integer speciesId = findSpeciesId(candidate.scientificName());
        String status = speciesId == null ? "PENDING" : "MATCHED";
        jdbc.update("""
                UPDATE ai_class_catalog
                SET review_status = :status,
                    matched_species_id = :speciesId,
                    reviewed_at = CURRENT_TIMESTAMP,
                    review_note = ''
                WHERE id = :id
                """,
                new MapSqlParameterSource()
                        .addValue("id", aiClassId)
                        .addValue("status", status)
                        .addValue("speciesId", speciesId));
        return new AiCatalogReviewResult(
                speciesId,
                speciesId == null ? null : findSpeciesSlug(speciesId),
                status,
                speciesId == null ? "已恢复为待审核" : "已恢复并重新映射");
    }

    private Candidate requireCandidate(Integer aiClassId) {
        List<Candidate> rows = jdbc.query("""
                SELECT id, class_index, common_name, scientific_name,
                       english_name, order_name, family_name
                FROM ai_class_catalog
                WHERE id = :id
                """,
                new MapSqlParameterSource("id", aiClassId),
                (rs, rowNum) -> new Candidate(
                        rs.getInt("id"),
                        rs.getInt("class_index"),
                        rs.getString("common_name"),
                        rs.getString("scientific_name"),
                        rs.getString("english_name"),
                        rs.getString("order_name"),
                        rs.getString("family_name")));
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("AI 类别不存在");
        }
        Candidate candidate = rows.get(0);
        if (isBlank(candidate.scientificName())) {
            throw new IllegalArgumentException("AI 类别缺少学名，无法收录");
        }
        return candidate;
    }

    private Integer ensureOrder(String orderName) {
        String scientificName = isBlank(orderName) ? "Unclassified" : orderName.trim();
        String code = uniqueCode(scientificName, "UNCLASSIFIED");
        Integer existing = firstId("""
                SELECT id FROM bird_order
                WHERE code = :code OR LOWER(scientific_name) = LOWER(:scientificName)
                LIMIT 1
                """, code, scientificName);
        if (existing != null) {
            return existing;
        }
        jdbc.update("""
                INSERT INTO bird_order
                  (code, name, scientific_name, sort_order)
                VALUES
                  (:code, :name, :scientificName, 1000)
                """,
                new MapSqlParameterSource()
                        .addValue("code", code)
                        .addValue("name", displayOrderName(scientificName))
                        .addValue("scientificName", scientificName));
        Integer inserted = firstId("""
                SELECT id FROM bird_order WHERE code = :code LIMIT 1
                """, code, scientificName);
        if (inserted == null) {
            throw new IllegalStateException("无法创建鸟类目级分类");
        }
        return inserted;
    }

    private Integer ensureFamily(Integer orderId, String familyName) {
        String scientificName = isBlank(familyName)
                ? "Unclassified"
                : familyName.trim();
        String code = uniqueCode(scientificName, "UNCLASSIFIED_FAMILY");
        Integer existing = firstId("""
                SELECT id FROM bird_family
                WHERE code = :code OR LOWER(scientific_name) = LOWER(:scientificName)
                LIMIT 1
                """, code, scientificName);
        if (existing != null) {
            return existing;
        }
        jdbc.update("""
                INSERT INTO bird_family
                  (order_id, code, name, scientific_name, sort_order)
                VALUES
                  (:orderId, :code, :name, :scientificName, 1000)
                """,
                new MapSqlParameterSource()
                        .addValue("orderId", orderId)
                        .addValue("code", code)
                        .addValue("name", isBlank(familyName) ? "未分类科" : scientificName)
                        .addValue("scientificName", scientificName));
        Integer inserted = firstId("""
                SELECT id FROM bird_family WHERE code = :code LIMIT 1
                """, code, scientificName);
        if (inserted == null) {
            throw new IllegalStateException("无法创建鸟类科级分类");
        }
        return inserted;
    }

    private Integer findSpeciesId(String scientificName) {
        List<Integer> ids = jdbc.query("""
                SELECT id FROM bird_species
                WHERE LOWER(REPLACE(scientific_name, ' ', '_')) =
                      LOWER(REPLACE(:scientificName, ' ', '_'))
                LIMIT 1
                """,
                new MapSqlParameterSource("scientificName", scientificName),
                (rs, rowNum) -> rs.getInt("id"));
        return ids.isEmpty() ? null : ids.get(0);
    }

    private String findSpeciesSlug(Integer speciesId) {
        List<String> values = jdbc.query("""
                SELECT slug FROM bird_species WHERE id = :id
                """,
                new MapSqlParameterSource("id", speciesId),
                (rs, rowNum) -> rs.getString("slug"));
        return values.isEmpty() ? null : values.get(0);
    }

    private void markMatched(Integer aiClassId, Integer speciesId) {
        jdbc.update("""
                UPDATE ai_class_catalog
                SET matched_species_id = :speciesId,
                    review_status = 'IMPORTED',
                    reviewed_at = CURRENT_TIMESTAMP,
                    review_note = ''
                WHERE id = :id
                """,
                new MapSqlParameterSource()
                        .addValue("id", aiClassId)
                        .addValue("speciesId", speciesId));
    }

    private Integer firstId(String sql, String code, String scientificName) {
        List<Integer> ids = jdbc.query(sql,
                new MapSqlParameterSource()
                        .addValue("code", code)
                        .addValue("scientificName", scientificName),
                (rs, rowNum) -> rs.getInt("id"));
        return ids.isEmpty() ? null : ids.get(0);
    }

    private String uniqueSlug(String base, Integer classIndex) {
        String candidate = base.isBlank() ? "ai-bird-" + classIndex : base;
        if (!slugExists(candidate)) {
            return candidate;
        }
        String suffix = classIndex == null ? "1" : String.valueOf(classIndex);
        String next = candidate + "-" + suffix;
        int attempt = 1;
        // 单次避让不够：base 与 base-<classIndex> 都可能已被占用，继续加序号直到唯一
        while (slugExists(next)) {
            attempt++;
            next = candidate + "-" + suffix + "-" + attempt;
        }
        return next;
    }

    private boolean slugExists(String slug) {
        List<Integer> ids = jdbc.query("""
                SELECT id FROM bird_species WHERE slug = :slug LIMIT 1
                """,
                new MapSqlParameterSource("slug", slug),
                (rs, rowNum) -> rs.getInt("id"));
        return !ids.isEmpty();
    }

    private String slugify(String value) {
        String normalized = Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-|-$)", "");
        return shorten(normalized, 86);
    }

    private String uniqueCode(String value, String fallback) {
        String code = value.toUpperCase(Locale.ROOT)
                .replaceAll("[^A-Z0-9]+", "_")
                .replaceAll("(^_|_$)", "");
        return shorten(code.isBlank() ? fallback : code, 64);
    }

    private String normalizeStatus(String status) {
        if (isBlank(status) || "ALL".equalsIgnoreCase(status)) {
            return "";
        }
        String normalized = status.trim().toUpperCase(Locale.ROOT);
        if (!REVIEW_STATUSES.contains(normalized)) {
            throw new IllegalArgumentException("未知的审核状态");
        }
        return normalized;
    }

    private String displayOrderName(String scientificName) {
        if (isBlank(scientificName)) {
            return "未分类目";
        }
        String value = scientificName.trim();
        return ORDER_NAMES.getOrDefault(value.toLowerCase(Locale.ROOT), value);
    }

    private String shorten(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        String trimmed = value.trim();
        return trimmed.length() <= maxLength
                ? trimmed
                : trimmed.substring(0, maxLength);
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private record Candidate(
            Integer id,
            Integer classIndex,
            String commonName,
            String scientificName,
            String englishName,
            String orderName,
            String familyName) {
    }
}
