package com.eco.bird.birdcatalog;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class BirdCatalogService {
    private static final int MAX_PAGE_SIZE = 60;
    private static final String ITEM_SELECT = """
            SELECT s.id,
                   s.slug,
                   s.common_name,
                   s.scientific_name,
                   s.english_name,
                   s.genus_name,
                   o.name AS order_name,
                   f.name AS family_name,
                   COALESCE(NULLIF(s.description, ''),
                            CONCAT(s.common_name, '属于', f.name, '，可在适合的栖息环境中观察。')) AS description,
                   s.image_url,
                   s.common_level,
                   s.residency,
                   s.protection_level,
                   s.representative,
                   (SELECT GROUP_CONCAT(h.name ORDER BY h.sort_order SEPARATOR '|')
                    FROM bird_species_habitat sh
                    JOIN bird_habitat h ON h.id = sh.habitat_id
                    WHERE sh.species_id = s.id) AS habitats
            FROM bird_species s
            JOIN bird_family f ON f.id = s.family_id
            JOIN bird_order o ON o.id = f.order_id
            """;

    private final NamedParameterJdbcTemplate jdbc;
    private final BirdPhotoService birdPhotoService;

    @Transactional(readOnly = true)
    public BirdSearchResponse search(
            String q,
            String order,
            Integer family,
            String habitat,
            String protection,
            String residency,
            boolean representative,
            int page,
            int size) {
        Query query = new Query(
                normalize(q), normalize(order), family, normalize(habitat),
                normalize(protection), normalize(residency), representative);
        int safePage = Math.max(1, page);
        int safeSize = Math.min(MAX_PAGE_SIZE, Math.max(1, size));

        MapSqlParameterSource allParameters = new MapSqlParameterSource();
        String allWhere = where(query, allParameters, null);
        Long totalValue = jdbc.queryForObject(
                "SELECT COUNT(*) FROM bird_species s JOIN bird_family f ON f.id = s.family_id "
                        + "JOIN bird_order o ON o.id = f.order_id " + allWhere,
                allParameters,
                Long.class);
        long total = totalValue == null ? 0 : totalValue;

        MapSqlParameterSource pageParameters = new MapSqlParameterSource(allParameters.getValues());
        pageParameters.addValue("limit", safeSize);
        pageParameters.addValue("offset", (safePage - 1) * safeSize);
        List<BirdItem> items = jdbc.query(
                ITEM_SELECT + allWhere
                        + " ORDER BY s.representative DESC, "
                        + "FIELD(s.common_level, '常见', '较常见', '少见', '罕见', '未标注'), "
                        + "o.sort_order, f.sort_order, s.common_name LIMIT :limit OFFSET :offset",
                pageParameters,
                this::mapItem);
        items = birdPhotoService.attachPreviews(items, 4);

        Map<String, List<BirdFacet>> facets = new LinkedHashMap<>();
        facets.put("orders", orderFacets(query));
        facets.put("families", familyFacets(query));
        facets.put("habitats", habitatFacets(query));
        facets.put("protections", valueFacets(query, "protection_level", "protections"));
        facets.put("residencies", valueFacets(query, "residency", "residencies"));

        int totalPages = total == 0 ? 0 : (int) Math.ceil(total / (double) safeSize);
        return new BirdSearchResponse(items, total, safePage, safeSize, totalPages, facets);
    }

    @Transactional(readOnly = true)
    public BirdItem findBySlug(String slug) {
        MapSqlParameterSource parameters = new MapSqlParameterSource("slug", slug);
        List<BirdItem> items = jdbc.query(
                ITEM_SELECT + " WHERE s.enabled = 1 AND s.slug = :slug",
                parameters,
                this::mapItem);
        if (items.isEmpty()) {
            return null;
        }
        return birdPhotoService.attachPreviews(items, 4).get(0);
    }

    @Transactional(readOnly = true)
    public BirdItem findByScientificName(String scientificName) {
        if (scientificName == null || scientificName.isBlank()) {
            return null;
        }
        String normalized = scientificName.trim().replace('_', ' ');
        MapSqlParameterSource parameters = new MapSqlParameterSource("scientificName", normalized);
        List<BirdItem> items = jdbc.query(
                ITEM_SELECT + " WHERE s.enabled = 1 AND LOWER(s.scientific_name) = LOWER(:scientificName)",
                parameters,
                this::mapItem);
        if (items.isEmpty()) {
            return null;
        }
        return birdPhotoService.attachPreviews(items, 4).get(0);
    }

    /**
     * 随机抽若干只已启用的物种，供「随机看鸟」星图用。
     *
     * @param limit 上限，内部按 MAX_PAGE_SIZE 夹紧
     * @return 随机的物种条目（可能少于 limit）
     */
    @Transactional(readOnly = true)
    public List<BirdItem> randomBirds(int limit) {
        int size = Math.min(MAX_PAGE_SIZE, Math.max(1, limit));
        MapSqlParameterSource parameters = new MapSqlParameterSource("limit", size);
        List<BirdItem> items = jdbc.query(
                ITEM_SELECT + " WHERE s.enabled = 1 ORDER BY RAND() LIMIT :limit",
                parameters,
                this::mapItem);
        if (items.isEmpty()) {
            return items;
        }
        return birdPhotoService.attachPreviews(items, 1);
    }
    /**
     * 读取某个物种的分节介绍内容（简介/分类/形态/栖息/习性/繁殖/保护/趣闻/辨识）。
     *
     * @param speciesId 物种主键
     * @return 按 sort_order 升序的分节列表；物种无文章时返回空列表
     */
    @Transactional(readOnly = true)
    public List<BirdArticleSection> findArticle(Integer speciesId) {
        if (speciesId == null) {
            return List.of();
        }
        return jdbc.query(
                """
                SELECT section, title, content, sort_order
                FROM bird_species_article
                WHERE species_id = :speciesId
                ORDER BY sort_order
                """,
                new MapSqlParameterSource("speciesId", speciesId),
                (rs, rowNum) -> new BirdArticleSection(
                        rs.getString("section"),
                        rs.getString("title"),
                        rs.getString("content"),
                        rs.getInt("sort_order")));
    }

    private List<BirdFacet> orderFacets(Query query) {
        MapSqlParameterSource parameters = new MapSqlParameterSource();
        String where = where(query, parameters, "order");
        return jdbc.query(
                "SELECT o.code AS facet_key, o.name AS facet_label, COUNT(DISTINCT s.id) AS facet_count "
                        + "FROM bird_species s JOIN bird_family f ON f.id = s.family_id "
                        + "JOIN bird_order o ON o.id = f.order_id " + where
                        + " GROUP BY o.id, o.code, o.name, o.sort_order ORDER BY o.sort_order",
                parameters,
                (rs, rowNum) -> facet(rs, null));
    }

    private List<BirdFacet> familyFacets(Query query) {
        MapSqlParameterSource parameters = new MapSqlParameterSource();
        String where = where(query, parameters, "family");
        return jdbc.query(
                "SELECT CAST(f.id AS CHAR) AS facet_key, f.name AS facet_label, "
                        + "o.code AS parent_key, COUNT(DISTINCT s.id) AS facet_count "
                        + "FROM bird_species s JOIN bird_family f ON f.id = s.family_id "
                        + "JOIN bird_order o ON o.id = f.order_id " + where
                        + " GROUP BY f.id, f.name, o.code, f.sort_order ORDER BY f.sort_order, f.name",
                parameters,
                (rs, rowNum) -> facet(rs, rs.getString("parent_key")));
    }

    private List<BirdFacet> habitatFacets(Query query) {
        MapSqlParameterSource parameters = new MapSqlParameterSource();
        String where = where(query, parameters, "habitat");
        return jdbc.query(
                "SELECT h.code AS facet_key, h.name AS facet_label, COUNT(DISTINCT s.id) AS facet_count "
                        + "FROM bird_species s JOIN bird_family f ON f.id = s.family_id "
                        + "JOIN bird_order o ON o.id = f.order_id "
                        + "JOIN bird_species_habitat sh ON sh.species_id = s.id "
                        + "JOIN bird_habitat h ON h.id = sh.habitat_id " + where
                        + " GROUP BY h.id, h.code, h.name, h.sort_order ORDER BY h.sort_order",
                parameters,
                (rs, rowNum) -> facet(rs, null));
    }

    private List<BirdFacet> valueFacets(Query query, String column, String excluded) {
        MapSqlParameterSource parameters = new MapSqlParameterSource();
        String where = where(query, parameters, excluded);
        return jdbc.query(
                "SELECT s." + column + " AS facet_key, s." + column
                        + " AS facet_label, COUNT(DISTINCT s.id) AS facet_count "
                        + "FROM bird_species s JOIN bird_family f ON f.id = s.family_id "
                        + "JOIN bird_order o ON o.id = f.order_id " + where
                        + " AND s." + column + " <> '未标注' "
                        + "GROUP BY s." + column + " ORDER BY facet_count DESC, s." + column,
                parameters,
                (rs, rowNum) -> facet(rs, null));
    }

    private String where(
            Query query,
            MapSqlParameterSource parameters,
            String excluded) {
        List<String> conditions = new ArrayList<>();
        conditions.add("s.enabled = 1");
        if (query.q() != null) {
            conditions.add("""
                    CONCAT_WS(' ', s.common_name, s.aliases, s.scientific_name, s.english_name,
                              s.pinyin, s.pinyin_initials, s.search_text, f.name, o.name)
                    LIKE :qLike
                    """);
            parameters.addValue("qLike", "%" + query.q() + "%");
        }
        if (query.order() != null && !"order".equals(excluded)) {
            conditions.add("o.code = :orderCode");
            parameters.addValue("orderCode", query.order());
        }
        if (query.family() != null && !"family".equals(excluded)) {
            conditions.add("f.id = :familyId");
            parameters.addValue("familyId", query.family());
        }
        if (query.habitat() != null && !"habitat".equals(excluded)) {
            conditions.add("""
                    EXISTS (
                      SELECT 1 FROM bird_species_habitat filter_sh
                      JOIN bird_habitat filter_h ON filter_h.id = filter_sh.habitat_id
                      WHERE filter_sh.species_id = s.id AND filter_h.code = :habitatCode
                    )
                    """);
            parameters.addValue("habitatCode", query.habitat());
        }
        if (query.protection() != null && !"protections".equals(excluded)) {
            conditions.add("s.protection_level = :protectionLevel");
            parameters.addValue("protectionLevel", query.protection());
        }
        if (query.residency() != null && !"residencies".equals(excluded)) {
            conditions.add("s.residency = :residency");
            parameters.addValue("residency", query.residency());
        }
        if (query.representative()) {
            conditions.add("s.representative = 1");
        }
        return " WHERE " + String.join(" AND ", conditions) + " ";
    }

    private BirdItem mapItem(ResultSet rs, int rowNum) throws SQLException {
        String habitatText = rs.getString("habitats");
        List<String> habitats = habitatText == null || habitatText.isBlank()
                ? List.of()
                : Arrays.asList(habitatText.split("\\|"));
        return new BirdItem(
                rs.getInt("id"),
                rs.getString("slug"),
                rs.getString("common_name"),
                rs.getString("scientific_name"),
                rs.getString("english_name"),
                rs.getString("genus_name"),
                rs.getString("order_name"),
                rs.getString("family_name"),
                rs.getString("description"),
                rs.getString("image_url"),
                rs.getString("common_level"),
                rs.getString("residency"),
                rs.getString("protection_level"),
                rs.getBoolean("representative"),
                habitats,
                0,
                List.of());
    }

    private BirdFacet facet(ResultSet rs, String parentKey) throws SQLException {
        return new BirdFacet(
                rs.getString("facet_key"),
                rs.getString("facet_label"),
                parentKey,
                rs.getLong("facet_count"));
    }

    private String normalize(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private record Query(
            String q,
            String order,
            Integer family,
            String habitat,
            String protection,
            String residency,
            boolean representative) {
    }
}
