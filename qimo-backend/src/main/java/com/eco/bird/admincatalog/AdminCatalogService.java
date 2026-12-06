package com.eco.bird.admincatalog;

import com.eco.bird.ai.BirdAiService;
import com.eco.bird.birdcatalog.BirdPhotoService;
import com.eco.bird.media.MediaStorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminCatalogService {
    private final NamedParameterJdbcTemplate jdbc;
    private final BirdAiService birdAiService;
    private final MediaStorageService mediaStorageService;
    private final BirdPhotoService birdPhotoService;

    @Transactional(readOnly = true)
    public List<AdminBirdCatalogItem> list(String q, boolean missingImage) {
        Set<String> modelNames = birdAiService.modelScientificNames().stream()
                .map(name -> name.toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());
        return jdbc.query("""
                SELECT s.id, s.common_name, s.scientific_name, s.image_url,
                       s.representative, s.updated_at, o.name AS order_name, f.name AS family_name
                FROM bird_species s
                JOIN bird_family f ON f.id = s.family_id
                JOIN bird_order o ON o.id = f.order_id
                WHERE s.enabled = 1
                  AND (:q = '' OR CONCAT_WS(' ', s.common_name, s.scientific_name,
                                            f.name, o.name) LIKE CONCAT('%', :q, '%'))
                  AND (:missingImage = FALSE OR s.image_url = '')
                ORDER BY o.sort_order, f.sort_order, s.common_name
                """,
                new MapSqlParameterSource()
                        .addValue("q", q == null ? "" : q.trim())
                        .addValue("missingImage", missingImage),
                (rs, rowNum) -> {
                    String scientificName = rs.getString("scientific_name");
                    return new AdminBirdCatalogItem(
                            rs.getInt("id"),
                            rs.getString("common_name"),
                            scientificName,
                            rs.getString("order_name"),
                            rs.getString("family_name"),
                            rs.getString("image_url"),
                            rs.getBoolean("representative"),
                            modelNames.contains(scientificName.toLowerCase(Locale.ROOT)),
                            rs.getTimestamp("updated_at") == null
                                    ? ""
                                    : rs.getTimestamp("updated_at").toLocalDateTime().toString());
                });
    }

    @Transactional
    public String updateImage(Integer speciesId, MultipartFile file) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM bird_species WHERE id = :id AND enabled = 1
                """,
                new MapSqlParameterSource("id", speciesId),
                Integer.class);
        if (count == null || count == 0) {
            throw new IllegalArgumentException("物种不存在");
        }
        String url = mediaStorageService.store("species", file);
        jdbc.update("""
                UPDATE bird_species SET image_url = :url WHERE id = :id
                """,
                new MapSqlParameterSource()
                        .addValue("url", url)
                        .addValue("id", speciesId));
        birdPhotoService.upsertOfficialCover(speciesId, url);
        return url;
    }
}
