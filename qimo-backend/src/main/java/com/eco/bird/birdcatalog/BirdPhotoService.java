package com.eco.bird.birdcatalog;

import com.eco.bird.media.MediaStorageService;
import com.eco.bird.media.StoredImage;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class BirdPhotoService {
    private static final int MAX_PAGE_SIZE = 60;

    private final NamedParameterJdbcTemplate jdbc;
    private final MediaStorageService mediaStorageService;

    @Transactional(readOnly = true)
    public BirdPhotoPage publicGallery(
            String slug,
            int page,
            int size) {
        SpeciesRecord species = requireSpeciesBySlug(slug);
        return list(species.id(), page, size);
    }

    @Transactional(readOnly = true)
    public BirdPhotoPage adminList(
            String q,
            String status,
            int page,
            int size) {
        int safePage = Math.max(1, page);
        int safeSize = Math.min(MAX_PAGE_SIZE, Math.max(1, size));
        String normalizedStatus = status == null ? "" : status.trim().toUpperCase(Locale.ROOT);
        if ("ALL".equals(normalizedStatus)) {
            normalizedStatus = "";
        }
        if (!normalizedStatus.isBlank()
                && !List.of("PENDING", "APPROVED", "REJECTED").contains(normalizedStatus)) {
            throw new IllegalArgumentException("未知的图集审核状态");
        }
        MapSqlParameterSource parameters = new MapSqlParameterSource()
                .addValue("q", q == null ? "" : q.trim())
                .addValue("status", normalizedStatus)
                .addValue("limit", safeSize)
                .addValue("offset", (safePage - 1) * safeSize);
        String where = """
                WHERE (:q = '' OR CONCAT_WS(' ', s.common_name, s.scientific_name,
                         p.caption, p.photographer) LIKE CONCAT('%', :q, '%'))
                  AND (:status = '' OR p.review_status = :status)
                """;
        Long totalValue = jdbc.queryForObject("""
                SELECT COUNT(*)
                FROM bird_photo p
                JOIN bird_species s ON s.id = p.species_id
                """ + where, parameters, Long.class);
        long total = totalValue == null ? 0 : totalValue;
        List<BirdPhotoItem> items = jdbc.query("""
                SELECT p.*, s.common_name, s.slug AS species_slug,
                       COALESCE(NULLIF(p.photographer, ''), NULLIF(u.nickname, ''), u.username)
                         AS photographer_name
                FROM bird_photo p
                JOIN bird_species s ON s.id = p.species_id
                LEFT JOIN users u ON u.id = p.uploaded_by
                """ + where + """
                ORDER BY FIELD(p.review_status, 'PENDING', 'APPROVED', 'REJECTED'),
                         p.created_at DESC, p.id DESC
                LIMIT :limit OFFSET :offset
                """, parameters, this::mapPhoto);
        return new BirdPhotoPage(
                items, total, safePage, safeSize,
                (long) safePage * safeSize < total);
    }

    /**
     * 当前用户在某个物种下上传过的照片，包含待审核与未通过，
     * 用于"上传后还能改"：投稿人自己能看到并编辑/撤回。
     */
    /**
     * 后台审核台：管理员改任意照片的说明与署名，不需要知道物种 id。
     */
    @Transactional
    public BirdPhotoItem updateMetaAsManager(
            Long photoId,
            String caption,
            String photographer) {
        List<Integer> species = jdbc.queryForList(
                "SELECT species_id FROM bird_photo WHERE id = :id",
                new MapSqlParameterSource().addValue("id", photoId),
                Integer.class);
        if (species.isEmpty()) {
            throw new IllegalArgumentException("照片不存在");
        }
        return updateMeta(photoId, species.get(0), null, true, caption, photographer);
    }

    @Transactional(readOnly = true)
    public List<BirdPhotoItem> mineAll(Integer userId, int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 200));
        return jdbc.query("""
                SELECT p.*, s.common_name, s.slug AS species_slug,
                       COALESCE(NULLIF(p.photographer, ''), NULLIF(u.nickname, ''), u.username)
                         AS photographer_name
                FROM bird_photo p
                JOIN bird_species s ON s.id = p.species_id
                LEFT JOIN users u ON u.id = p.uploaded_by
                WHERE p.uploaded_by = :userId
                ORDER BY p.created_at DESC, p.id DESC
                LIMIT :limit
                """,
                new MapSqlParameterSource()
                        .addValue("userId", userId)
                        .addValue("limit", safeLimit),
                this::mapPhoto);
    }

    @Transactional(readOnly = true)
    public List<BirdPhotoItem> mine(Integer speciesId, Integer userId) {
        requireSpecies(speciesId);
        return jdbc.query("""
                SELECT p.*, s.common_name, s.slug AS species_slug,
                       COALESCE(NULLIF(p.photographer, ''), NULLIF(u.nickname, ''), u.username)
                         AS photographer_name
                FROM bird_photo p
                JOIN bird_species s ON s.id = p.species_id
                LEFT JOIN users u ON u.id = p.uploaded_by
                WHERE p.species_id = :speciesId AND p.uploaded_by = :userId
                ORDER BY p.created_at DESC, p.id DESC
                LIMIT 60
                """,
                new MapSqlParameterSource()
                        .addValue("speciesId", speciesId)
                        .addValue("userId", userId),
                this::mapPhoto);
    }

    @Transactional(readOnly = true)
    public List<BirdItem> attachPreviews(List<BirdItem> birds, int previewLimit) {
        if (birds.isEmpty()) {
            return birds;
        }
        List<Integer> ids = birds.stream().map(BirdItem::id).toList();
        MapSqlParameterSource parameters = new MapSqlParameterSource()
                .addValue("ids", ids)
                .addValue("limit", Math.max(1, previewLimit));
        Map<Integer, Integer> counts = new LinkedHashMap<>();
        jdbc.query("""
                SELECT species_id, COUNT(*) AS photo_count
                FROM bird_photo
                WHERE species_id IN (:ids)
                  AND visibility = 'PUBLIC'
                  AND review_status = 'APPROVED'
                GROUP BY species_id
                """, parameters, rs -> {
            counts.put(rs.getInt("species_id"), rs.getInt("photo_count"));
        });
        Map<Integer, List<BirdPhotoItem>> previews = new LinkedHashMap<>();
        jdbc.query("""
                SELECT ranked.*
                FROM (
                  SELECT p.*, s.common_name, s.slug AS species_slug,
                         COALESCE(NULLIF(p.photographer, ''), NULLIF(u.nickname, ''), u.username)
                           AS photographer_name,
                         ROW_NUMBER() OVER (
                           PARTITION BY p.species_id
                           ORDER BY p.is_cover DESC, p.sort_order, p.created_at DESC, p.id DESC
                         ) AS row_num
                  FROM bird_photo p
                  JOIN bird_species s ON s.id = p.species_id
                  LEFT JOIN users u ON u.id = p.uploaded_by
                  WHERE p.species_id IN (:ids)
                    AND p.visibility = 'PUBLIC'
                    AND p.review_status = 'APPROVED'
                ) ranked
                WHERE ranked.row_num <= :limit
                ORDER BY ranked.species_id, ranked.row_num
                """, parameters, rs -> {
            int speciesId = rs.getInt("species_id");
            previews.computeIfAbsent(speciesId, ignored -> new ArrayList<>())
                    .add(mapPhoto(rs, 0));
        });
        return birds.stream()
                .map(bird -> withPhotos(
                        bird,
                        counts.getOrDefault(bird.id(), 0),
                        previews.getOrDefault(bird.id(), List.of())))
                .toList();
    }

    @Transactional
    public BirdPhotoItem upload(
            Integer userId,
            Integer speciesId,
            MultipartFile file,
            String caption,
            String photographer,
            boolean manager) {
        requireSpecies(speciesId);
        StoredImage stored = mediaStorageService.storeGalleryImage(
                "bird-gallery", file);
        String reviewStatus = manager ? "APPROVED" : "PENDING";
        String sourceType = manager ? "OFFICIAL" : "COMMUNITY";
        int existing = countPublicApproved(speciesId);
        int cover = manager && existing == 0 ? 1 : 0;
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update("""
                INSERT INTO bird_photo
                  (species_id, uploaded_by, source_type, image_url, thumbnail_url,
                   caption, photographer, visibility, review_status, is_cover,
                   sort_order, width, height, file_size)
                VALUES
                  (:speciesId, :userId, :sourceType, :imageUrl, :thumbnailUrl,
                   :caption, :photographer, 'PUBLIC', :reviewStatus, :cover,
                   0, :width, :height, :fileSize)
                """,
                new MapSqlParameterSource()
                        .addValue("speciesId", speciesId)
                        .addValue("userId", userId)
                        .addValue("sourceType", sourceType)
                        .addValue("imageUrl", stored.imageUrl())
                        .addValue("thumbnailUrl", stored.thumbnailUrl())
                        .addValue("caption", shorten(caption, 300))
                        .addValue("photographer", shorten(photographer, 80))
                        .addValue("reviewStatus", reviewStatus)
                        .addValue("cover", cover)
                        .addValue("width", stored.width())
                        .addValue("height", stored.height())
                        .addValue("fileSize", stored.fileSize()),
                keyHolder,
                new String[]{"id"});
        Number id = keyHolder.getKey();
        if (id == null) {
            throw new IllegalStateException("照片保存成功但无法读取主键");
        }
        return findById(id.longValue());
    }

    @Transactional
    public void publishObservation(
            Integer userId,
            Long observationId,
            Integer speciesId,
            String photoUrl,
            String caption,
            LocalDate observedAt) {
        if (photoUrl == null || photoUrl.isBlank()) {
            return;
        }
        jdbc.update("""
                INSERT INTO bird_photo
                  (species_id, uploaded_by, source_type, source_observation_id,
                   image_url, thumbnail_url, caption, observed_at, visibility,
                   review_status, is_cover, sort_order)
                VALUES
                  (:speciesId, :userId, 'OBSERVATION', :observationId,
                   :imageUrl, :thumbnailUrl, :caption, :observedAt, 'PUBLIC',
                   'PENDING', 0, 0)
                ON DUPLICATE KEY UPDATE
                  caption = VALUES(caption),
                  observed_at = VALUES(observed_at),
                  source_observation_id = VALUES(source_observation_id),
                  updated_at = CURRENT_TIMESTAMP
                """,
                new MapSqlParameterSource()
                        .addValue("speciesId", speciesId)
                        .addValue("userId", userId)
                        .addValue("observationId", observationId)
                        .addValue("imageUrl", photoUrl)
                        .addValue("thumbnailUrl", mediaStorageService.thumbnailUrl(photoUrl))
                        .addValue("caption", shorten(caption, 300))
                        .addValue("observedAt", observedAt));
    }

    @Transactional
    public void upsertOfficialCover(Integer speciesId, String imageUrl) {
        if (imageUrl == null || imageUrl.isBlank()) {
            return;
        }
        jdbc.update("""
                UPDATE bird_photo
                SET is_cover = 0
                WHERE species_id = :speciesId
                """, new MapSqlParameterSource("speciesId", speciesId));
        jdbc.update("""
                INSERT INTO bird_photo
                  (species_id, source_type, image_url, thumbnail_url, caption,
                   visibility, review_status, is_cover, sort_order)
                VALUES
                  (:speciesId, 'OFFICIAL', :imageUrl, :thumbnailUrl, '物种主图',
                   'PUBLIC', 'APPROVED', 1, -100)
                ON DUPLICATE KEY UPDATE
                  thumbnail_url = VALUES(thumbnail_url),
                  visibility = 'PUBLIC',
                  review_status = 'APPROVED',
                  is_cover = 1,
                  updated_at = CURRENT_TIMESTAMP
                """,
                new MapSqlParameterSource()
                        .addValue("speciesId", speciesId)
                        .addValue("imageUrl", imageUrl)
                        .addValue("thumbnailUrl", mediaStorageService.thumbnailUrl(imageUrl)));
    }

    @Transactional
    public void review(Long photoId, String status) {
        String normalized = status == null ? "" : status.toUpperCase(Locale.ROOT);
        if (!List.of("APPROVED", "REJECTED").contains(normalized)) {
            throw new IllegalArgumentException("审核状态不正确");
        }
        int updated = jdbc.update("""
                UPDATE bird_photo
                SET review_status = :status,
                    visibility = CASE WHEN :status = 'APPROVED' THEN 'PUBLIC' ELSE 'PRIVATE' END,
                    -- 驳回时同步清掉封面标记，否则私密照片仍占着 is_cover=1，会被保证逻辑漏算成两张封面
                    is_cover = CASE WHEN :status = 'APPROVED' THEN is_cover ELSE 0 END,
                    updated_at = CURRENT_TIMESTAMP
                WHERE id = :id
                """,
                new MapSqlParameterSource()
                        .addValue("id", photoId)
                        .addValue("status", normalized));
        if (updated == 0) {
            throw new IllegalArgumentException("照片不存在");
        }
        ensureCover(jdbc.queryForObject("""
                SELECT species_id FROM bird_photo WHERE id = :id
                """, new MapSqlParameterSource("id", photoId), Integer.class));
    }

    @Transactional
    public void setCover(Long photoId) {
        List<Integer> ids = jdbc.query("""
                SELECT species_id FROM bird_photo WHERE id = :id
                """,
                new MapSqlParameterSource("id", photoId),
                (rs, rowNum) -> rs.getInt("species_id"));
        if (ids.isEmpty()) {
            throw new IllegalArgumentException("照片不存在");
        }
        int speciesId = ids.get(0);
        jdbc.update("""
                UPDATE bird_photo SET is_cover = 0 WHERE species_id = :speciesId
                """, new MapSqlParameterSource("speciesId", speciesId));
        jdbc.update("""
                UPDATE bird_photo
                SET is_cover = 1, review_status = 'APPROVED', visibility = 'PUBLIC'
                WHERE id = :id
                """, new MapSqlParameterSource("id", photoId));
        jdbc.update("""
                UPDATE bird_species
                SET image_url = (
                  SELECT image_url FROM bird_photo WHERE id = :id
                )
                WHERE id = :speciesId
                """, new MapSqlParameterSource()
                .addValue("id", photoId)
                .addValue("speciesId", speciesId));
    }

    /** 管理端按照片 ID 删除，不限定物种。 */
    /**
     * 修改照片说明与摄影者。只有上传者本人或具备图集管理权限的人可以改。
     * 不改图片本身——换图请删除后重新上传（媒体文件是内容寻址存储）。
     */
    @Transactional
    public BirdPhotoItem updateMeta(
            Long photoId,
            Integer speciesId,
            Integer userId,
            boolean manager,
            String caption,
            String photographer) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("id", photoId)
                .addValue("speciesId", speciesId)
                .addValue("caption", shorten(caption, 300))
                .addValue("photographer", shorten(photographer, 80));
        List<Integer> owners = jdbc.query("""
                SELECT uploaded_by FROM bird_photo
                WHERE id = :id AND species_id = :speciesId
                """, params,
                (rs, rowNum) -> {
                    Object uploader = rs.getObject("uploaded_by");
                    return uploader == null ? null : ((Number) uploader).intValue();
                });
        if (owners.isEmpty()) {
            throw new IllegalArgumentException("照片不存在或不属于该物种");
        }
        Integer owner = owners.get(0);
        if (!manager && (owner == null || !owner.equals(userId))) {
            throw new IllegalArgumentException("只能修改自己上传的照片");
        }
        jdbc.update("""
                UPDATE bird_photo
                SET caption = :caption, photographer = :photographer
                WHERE id = :id AND species_id = :speciesId
                """, params);
        return findById(photoId);
    }

    public boolean delete(Long photoId, Integer userId, boolean manager) {
        return delete(photoId, null, userId, manager);
    }

    /**
     * 删除照片。
     *
     * @param speciesId 非空时要求照片确实属于该物种，避免借别人的 URL 越权删除
     */
    @Transactional
    public boolean delete(Long photoId, Integer speciesId, Integer userId, boolean manager) {
        // 物种 ID 为 null 表示管理端按照片 ID 直接删，此时不加物种约束
        String speciesClause = speciesId == null ? "" : " AND species_id = :speciesId";
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("id", photoId)
                .addValue("speciesId", speciesId);
        List<PhotoOwnership> rows = jdbc.query("""
                SELECT image_url, uploaded_by FROM bird_photo WHERE id = :id
                """ + speciesClause, params,
                (rs, rowNum) -> {
                    Object uploader = rs.getObject("uploaded_by");
                    return new PhotoOwnership(
                            rs.getString("image_url"),
                            uploader == null ? null : ((Number) uploader).intValue());
                });
        if (rows.isEmpty()) {
            return false;
        }
        PhotoOwnership photo = rows.get(0);
        if (!manager && !userId.equals(photo.uploadedBy())) {
            throw new IllegalArgumentException("只能删除自己上传的照片");
        }
        jdbc.update("""
                DELETE FROM bird_photo WHERE id = :id
                """ + speciesClause, params);
        mediaStorageService.deleteByUrl(photo.imageUrl());
        return true;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> stats() {
        return jdbc.queryForObject("""
                SELECT COUNT(*) AS total,
                       SUM(CASE WHEN review_status = 'PENDING' THEN 1 ELSE 0 END) AS pending,
                       SUM(CASE WHEN review_status = 'APPROVED' THEN 1 ELSE 0 END) AS approved,
                       SUM(CASE WHEN source_type = 'OBSERVATION' THEN 1 ELSE 0 END) AS observations
                FROM bird_photo
                """, new MapSqlParameterSource(), (rs, rowNum) -> {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("total", rs.getInt("total"));
            result.put("pending", rs.getInt("pending"));
            result.put("approved", rs.getInt("approved"));
            result.put("observations", rs.getInt("observations"));
            return result;
        });
    }

    private BirdPhotoPage list(Integer speciesId, int page, int size) {
        int safePage = Math.max(1, page);
        int safeSize = Math.min(MAX_PAGE_SIZE, Math.max(1, size));
        MapSqlParameterSource parameters = new MapSqlParameterSource()
                .addValue("speciesId", speciesId)
                .addValue("limit", safeSize)
                .addValue("offset", (safePage - 1) * safeSize);
        Long totalValue = jdbc.queryForObject("""
                SELECT COUNT(*)
                FROM bird_photo
                WHERE species_id = :speciesId
                  AND visibility = 'PUBLIC'
                  AND review_status = 'APPROVED'
                """, parameters, Long.class);
        long total = totalValue == null ? 0 : totalValue;
        List<BirdPhotoItem> items = jdbc.query("""
                SELECT p.*, s.common_name, s.slug AS species_slug,
                       COALESCE(NULLIF(p.photographer, ''), NULLIF(u.nickname, ''), u.username)
                         AS photographer_name
                FROM bird_photo p
                JOIN bird_species s ON s.id = p.species_id
                LEFT JOIN users u ON u.id = p.uploaded_by
                WHERE p.species_id = :speciesId
                  AND p.visibility = 'PUBLIC'
                  AND p.review_status = 'APPROVED'
                ORDER BY p.is_cover DESC, p.sort_order, p.created_at DESC, p.id DESC
                LIMIT :limit OFFSET :offset
                """, parameters, this::mapPhoto);
        return new BirdPhotoPage(
                items, total, safePage, safeSize,
                (long) safePage * safeSize < total);
    }

    private int countPublicApproved(Integer speciesId) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM bird_photo
                WHERE species_id = :speciesId
                  AND visibility = 'PUBLIC'
                  AND review_status = 'APPROVED'
                """,
                new MapSqlParameterSource("speciesId", speciesId),
                Integer.class);
        return count == null ? 0 : count;
    }

    private void ensureCover(Integer speciesId) {
        if (speciesId == null || countCover(speciesId) > 0) {
            return;
        }
        jdbc.update("""
                UPDATE bird_photo
                SET is_cover = 1
                WHERE id = (
                  SELECT id FROM (
                    SELECT id FROM bird_photo
                    WHERE species_id = :speciesId
                      AND visibility = 'PUBLIC'
                      AND review_status = 'APPROVED'
                    ORDER BY sort_order, created_at DESC, id DESC
                    LIMIT 1
                  ) candidate
                )
                """, new MapSqlParameterSource("speciesId", speciesId));
    }

    private int countCover(Integer speciesId) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM bird_photo
                WHERE species_id = :speciesId AND is_cover = 1
                  AND visibility = 'PUBLIC' AND review_status = 'APPROVED'
                """,
                new MapSqlParameterSource("speciesId", speciesId),
                Integer.class);
        return count == null ? 0 : count;
    }

    private BirdPhotoItem findById(Long id) {
        List<BirdPhotoItem> rows = jdbc.query("""
                SELECT p.*, s.common_name, s.slug AS species_slug,
                       COALESCE(NULLIF(p.photographer, ''), NULLIF(u.nickname, ''), u.username)
                         AS photographer_name
                FROM bird_photo p
                JOIN bird_species s ON s.id = p.species_id
                LEFT JOIN users u ON u.id = p.uploaded_by
                WHERE p.id = :id
                """, new MapSqlParameterSource("id", id), this::mapPhoto);
        if (rows.isEmpty()) {
            throw new IllegalStateException("照片记录不存在");
        }
        return rows.get(0);
    }

    private SpeciesRecord requireSpeciesBySlug(String slug) {
        List<SpeciesRecord> rows = jdbc.query("""
                SELECT id, common_name, slug FROM bird_species
                WHERE slug = :slug AND enabled = 1
                """, new MapSqlParameterSource("slug", slug),
                (rs, rowNum) -> new SpeciesRecord(
                        rs.getInt("id"), rs.getString("common_name"), rs.getString("slug")));
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("未找到该鸟类");
        }
        return rows.get(0);
    }

    private SpeciesRecord requireSpecies(Integer speciesId) {
        List<SpeciesRecord> rows = jdbc.query("""
                SELECT id, common_name, slug FROM bird_species
                WHERE id = :id AND enabled = 1
                """, new MapSqlParameterSource("id", speciesId),
                (rs, rowNum) -> new SpeciesRecord(
                        rs.getInt("id"), rs.getString("common_name"), rs.getString("slug")));
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("未找到该鸟类");
        }
        return rows.get(0);
    }

    private BirdPhotoItem mapPhoto(ResultSet rs, int rowNum) throws SQLException {
        Object observedAt = rs.getObject("observed_at");
        return new BirdPhotoItem(
                rs.getLong("id"),
                rs.getInt("species_id"),
                rs.getString("common_name"),
                rs.getString("species_slug"),
                rs.getString("image_url"),
                blankFallback(rs.getString("thumbnail_url"), rs.getString("image_url")),
                rs.getString("caption"),
                rs.getString("photographer_name"),
                rs.getString("source_type"),
                rs.getString("review_status"),
                observedAt == null ? "" : observedAt.toString(),
                rs.getString("location"),
                rs.getBoolean("is_cover"),
                rs.getTimestamp("created_at") == null
                        ? ""
                        : rs.getTimestamp("created_at").toLocalDateTime().toString(),
                rs.getObject("uploaded_by") == null
                        ? null
                        : ((Number) rs.getObject("uploaded_by")).intValue());
    }

    private BirdItem withPhotos(
            BirdItem bird,
            int photoCount,
            List<BirdPhotoItem> previews) {
        return new BirdItem(
                bird.id(), bird.slug(), bird.commonName(), bird.scientificName(),
                bird.englishName(), bird.genusName(), bird.orderName(),
                bird.familyName(), bird.description(), bird.imageUrl(),
                bird.commonLevel(), bird.residency(), bird.protectionLevel(),
                bird.representative(), bird.habitats(), photoCount, previews);
    }

    private String blankFallback(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private String shorten(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        String trimmed = value.trim();
        return trimmed.length() <= maxLength ? trimmed : trimmed.substring(0, maxLength);
    }

    private record SpeciesRecord(Integer id, String commonName, String slug) {
    }

    private record PhotoOwnership(String imageUrl, Integer uploadedBy) {
    }
}
