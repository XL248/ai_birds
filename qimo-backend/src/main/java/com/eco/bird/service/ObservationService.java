package com.eco.bird.service;

import com.eco.bird.birdcatalog.BirdPhotoService;
import com.eco.bird.dto.ObservationDTO;
import com.eco.bird.dto.ObservationSessionDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ObservationService {
    private final NamedParameterJdbcTemplate jdbc;
    private final BirdPhotoService birdPhotoService;

    @Transactional
    public ObservationDTO create(
            Integer userId,
            Long sessionId,
            Integer speciesId,
            String birdName,
            String observedAt,
            String location,
            Integer quantity,
            String note,
            String photoUrl,
            boolean publishToGallery) {
        SpeciesRef species = resolveSpecies(speciesId, birdName);
        validateSession(userId, sessionId);
        LocalDate date;
        try {
            date = observedAt == null || observedAt.isBlank()
                    ? LocalDate.now()
                    : LocalDate.parse(observedAt);
        } catch (Exception exception) {
            throw new IllegalArgumentException("观察日期格式不正确");
        }
        if (date.isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("观察日期不能晚于今天");
        }
        int safeQuantity = quantity == null ? 1 : Math.max(1, quantity);
        String safeLocation = trimToLength(location, 128);
        String safeNote = trimToLength(note, 500);
        String safePhotoUrl = trimToLength(photoUrl, 255);

        MapSqlParameterSource parameters = new MapSqlParameterSource()
                .addValue("userId", userId)
                .addValue("sessionId", sessionId)
                .addValue("speciesId", species.id())
                .addValue("observedAt", Date.valueOf(date))
                .addValue("location", safeLocation)
                .addValue("quantity", safeQuantity)
                .addValue("note", safeNote)
                .addValue("photoUrl", safePhotoUrl);
        jdbc.update("""
                INSERT INTO bird_observations
                  (user_id, session_id, species_id, observed_at, location, quantity, note, photo_url)
                VALUES
                  (:userId, :sessionId, :speciesId, :observedAt, :location, :quantity, :note, :photoUrl)
                """, parameters);
        Long id = jdbc.queryForObject(
                "SELECT LAST_INSERT_ID()", new MapSqlParameterSource(), Long.class);
        ObservationDTO observation = findById(userId, id);
        if (publishToGallery && observation != null) {
            birdPhotoService.publishObservation(
                    userId, observation.getId(), observation.getSpeciesId(),
                    observation.getPhotoUrl(), observation.getNote(),
                    observation.getObservedAt());
        }
        return observation;
    }

    @Transactional(readOnly = true)
    public List<ObservationDTO> list(Integer userId) {
        return jdbc.query("""
                SELECT o.id,
                       o.session_id,
                       o.species_id,
                       s.slug AS species_slug,
                       s.common_name,
                       o.observed_at,
                       o.location,
                       o.quantity,
                       o.note,
                       o.photo_url,
                       o.created_at
                FROM bird_observations o
                JOIN bird_species s ON s.id = o.species_id
                WHERE o.user_id = :userId
                ORDER BY o.observed_at DESC, o.id DESC
                """,
                new MapSqlParameterSource("userId", userId),
                this::mapObservation);
    }

    /**
     * 本地观察动态：按地点关键词（城市名）聚合最近 N 天里被记录到的物种。
     * 供首页「本地最近记录」使用，不需要登录。
     */
    @Transactional(readOnly = true)
    public Map<String, Object> localActivity(String keyword, int days) {
        int window = Math.max(1, Math.min(days, 365));
        String like = "%" + (keyword == null ? "" : keyword.trim()) + "%";
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("keyword", like)
                .addValue("window", window);

        List<Map<String, Object>> species = jdbc.query("""
                SELECT s.id,
                       s.slug,
                       s.common_name,
                       COUNT(*) AS record_count,
                       MAX(o.observed_at) AS last_observed_at,
                       MAX(o.location) AS location
                FROM bird_observations o
                JOIN bird_species s ON s.id = o.species_id
                WHERE o.location LIKE :keyword
                  AND o.observed_at >= DATE_SUB(CURDATE(), INTERVAL :window DAY)
                GROUP BY s.id, s.slug, s.common_name
                ORDER BY record_count DESC, last_observed_at DESC
                LIMIT 8
                """,
                params,
                (rs, rowNum) -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("id", rs.getInt("id"));
                    row.put("slug", rs.getString("slug"));
                    row.put("commonName", rs.getString("common_name"));
                    row.put("recordCount", rs.getInt("record_count"));
                    row.put("lastObservedAt", String.valueOf(rs.getDate("last_observed_at")));
                    row.put("location", rs.getString("location"));
                    return row;
                });

        Map<String, Object> summary = jdbc.queryForMap("""
                SELECT COUNT(*) AS record_count,
                       COUNT(DISTINCT species_id) AS species_count,
                       COUNT(DISTINCT location) AS spot_count
                FROM bird_observations
                WHERE location LIKE :keyword
                  AND observed_at >= DATE_SUB(CURDATE(), INTERVAL :window DAY)
                """, params);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("species", species);
        result.put("recordCount", ((Number) summary.get("record_count")).intValue());
        result.put("speciesCount", ((Number) summary.get("species_count")).intValue());
        result.put("spotCount", ((Number) summary.get("spot_count")).intValue());
        result.put("windowDays", window);
        return result;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> status(Integer userId, Integer speciesId, String birdName) {
        SpeciesRef species = resolveSpecies(speciesId, birdName);
        Map<String, Object> result = new LinkedHashMap<>();
        if (userId == null) {
            result.put("observed", false);
            result.put("observationCount", 0);
            result.put("lastObservedAt", null);
            return result;
        }
        Map<String, Object> row = jdbc.queryForMap("""
                SELECT COUNT(*) AS observation_count,
                       MAX(observed_at) AS last_observed_at
                FROM bird_observations
                WHERE user_id = :userId AND species_id = :speciesId
                """,
                new MapSqlParameterSource()
                        .addValue("userId", userId)
                        .addValue("speciesId", species.id()));
        int count = ((Number) row.get("observation_count")).intValue();
        result.put("observed", count > 0);
        result.put("observationCount", count);
        result.put("lastObservedAt", row.get("last_observed_at"));
        return result;
    }

    @Transactional(readOnly = true)
    public int speciesCount(Integer userId) {        Integer count = jdbc.queryForObject("""
                SELECT COUNT(DISTINCT species_id)
                FROM bird_observations
                WHERE user_id = :userId
                """,
                new MapSqlParameterSource("userId", userId),
                Integer.class);
        return count == null ? 0 : count;
    }

    @Transactional(readOnly = true)
    public Map<Integer, Integer> speciesCountsByUser() {
        Map<Integer, Integer> counts = new LinkedHashMap<>();
        jdbc.query("""
                SELECT user_id, COUNT(DISTINCT species_id) AS species_count
                FROM bird_observations
                GROUP BY user_id
                """,
                new MapSqlParameterSource(),
                rs -> {
                    counts.put(rs.getInt("user_id"), rs.getInt("species_count"));
                });
        return counts;
    }

    @Transactional
    public boolean delete(Integer userId, Long observationId) {
        return jdbc.update("""
                DELETE FROM bird_observations
                WHERE id = :id AND user_id = :userId
                """,
                new MapSqlParameterSource()
                        .addValue("id", observationId)
                        .addValue("userId", userId)) > 0;
    }

    @Transactional
    public int deleteSpeciesObservations(Integer userId, Integer speciesId, String birdName) {
        SpeciesRef species = resolveSpecies(speciesId, birdName);
        return jdbc.update("""
                DELETE FROM bird_observations
                WHERE user_id = :userId AND species_id = :speciesId
                """,
                new MapSqlParameterSource()
                        .addValue("userId", userId)
                        .addValue("speciesId", species.id()));
    }

    private ObservationDTO findById(Integer userId, Long id) {
        List<ObservationDTO> results = jdbc.query("""
                SELECT o.id,
                       o.session_id,
                       o.species_id,
                       s.slug AS species_slug,
                       s.common_name,
                       o.observed_at,
                       o.location,
                       o.quantity,
                       o.note,
                       o.photo_url,
                       o.created_at
                FROM bird_observations o
                JOIN bird_species s ON s.id = o.species_id
                WHERE o.id = :id AND o.user_id = :userId
                """,
                new MapSqlParameterSource()
                        .addValue("id", id)
                        .addValue("userId", userId),
                this::mapObservation);
        return results.isEmpty() ? null : results.get(0);
    }

    private SpeciesRef resolveSpecies(Integer speciesId, String birdName) {
        List<SpeciesRef> species;
        if (speciesId != null) {
            species = jdbc.query("""
                    SELECT id, common_name, slug
                    FROM bird_species
                    WHERE id = :id AND enabled = 1
                    """,
                    new MapSqlParameterSource("id", speciesId),
                    (rs, rowNum) -> new SpeciesRef(
                            rs.getInt("id"), rs.getString("common_name"), rs.getString("slug")));
        } else {
            species = jdbc.query("""
                    SELECT id, common_name, slug
                    FROM bird_species
                    WHERE common_name = :birdName AND enabled = 1
                    LIMIT 1
                    """,
                    new MapSqlParameterSource("birdName",
                            birdName == null ? "" : birdName.trim()),
                    (rs, rowNum) -> new SpeciesRef(
                            rs.getInt("id"), rs.getString("common_name"), rs.getString("slug")));
        }
        if (species.isEmpty()) {
            throw new IllegalArgumentException("未找到对应的鸟类");
        }
        return species.get(0);
    }

    private ObservationDTO mapObservation(ResultSet rs, int rowNum) throws SQLException {
        ObservationDTO dto = new ObservationDTO();
        dto.setId(rs.getLong("id"));
        long sessionId = rs.getLong("session_id");
        dto.setSessionId(rs.wasNull() ? null : sessionId);
        dto.setSpeciesId(rs.getInt("species_id"));
        dto.setSpeciesSlug(rs.getString("species_slug"));
        dto.setBirdName(rs.getString("common_name"));
        dto.setObservedAt(rs.getDate("observed_at").toLocalDate());
        dto.setLocation(rs.getString("location"));
        dto.setQuantity(rs.getInt("quantity"));
        dto.setNote(rs.getString("note"));
        dto.setPhotoUrl(rs.getString("photo_url"));
        dto.setCreatedAt(rs.getObject("created_at", LocalDateTime.class));
        return dto;
    }

    private String trimToLength(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        String trimmed = value.trim();
        return trimmed.length() <= maxLength ? trimmed : trimmed.substring(0, maxLength);
    }

    @Transactional
    public ObservationSessionDTO createSession(
            Integer userId,
            String startedAt,
            String location,
            String weather,
            String notes) {
        LocalDate date;
        try {
            date = startedAt == null || startedAt.isBlank()
                    ? LocalDate.now()
                    : LocalDate.parse(startedAt);
        } catch (Exception exception) {
            throw new IllegalArgumentException("观鸟日期格式不正确");
        }
        if (date.isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("观鸟日期不能晚于今天");
        }
        jdbc.update("""
                INSERT INTO birding_sessions (user_id, started_at, location, weather, notes)
                VALUES (:userId, :startedAt, :location, :weather, :notes)
                """,
                new MapSqlParameterSource()
                        .addValue("userId", userId)
                        .addValue("startedAt", Date.valueOf(date))
                        .addValue("location", trimToLength(location, 128))
                        .addValue("weather", trimToLength(weather, 64))
                        .addValue("notes", trimToLength(notes, 500)));
        Long id = jdbc.queryForObject(
                "SELECT LAST_INSERT_ID()", new MapSqlParameterSource(), Long.class);
        return listSessions(userId).stream()
                .filter(session -> session.getId().equals(id))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("观鸟清单创建失败"));
    }

    @Transactional(readOnly = true)
    public List<ObservationSessionDTO> listSessions(Integer userId) {
        return jdbc.query("""
                SELECT s.id,
                       s.started_at,
                       s.location,
                       s.weather,
                       s.notes,
                       s.created_at,
                       COUNT(o.id) AS observation_count,
                       COUNT(DISTINCT o.species_id) AS species_count,
                       COALESCE(SUM(o.quantity), 0) AS total_quantity
                FROM birding_sessions s
                LEFT JOIN bird_observations o ON o.session_id = s.id
                WHERE s.user_id = :userId
                GROUP BY s.id, s.started_at, s.location, s.weather, s.notes, s.created_at
                ORDER BY s.started_at DESC, s.id DESC
                """,
                new MapSqlParameterSource("userId", userId),
                (rs, rowNum) -> {
                    ObservationSessionDTO dto = new ObservationSessionDTO();
                    dto.setId(rs.getLong("id"));
                    dto.setStartedAt(rs.getDate("started_at").toLocalDate());
                    dto.setLocation(rs.getString("location"));
                    dto.setWeather(rs.getString("weather"));
                    dto.setNotes(rs.getString("notes"));
                    dto.setObservationCount(rs.getInt("observation_count"));
                    dto.setSpeciesCount(rs.getInt("species_count"));
                    dto.setTotalQuantity(rs.getInt("total_quantity"));
                    dto.setCreatedAt(rs.getObject("created_at", LocalDateTime.class));
                    return dto;
                });
    }

    private void validateSession(Integer userId, Long sessionId) {
        if (sessionId == null) {
            return;
        }
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM birding_sessions
                WHERE id = :sessionId AND user_id = :userId
                """,
                new MapSqlParameterSource()
                        .addValue("sessionId", sessionId)
                        .addValue("userId", userId),
                Integer.class);
        if (count == null || count == 0) {
            throw new IllegalArgumentException("观鸟清单不存在");
        }
    }

    private record SpeciesRef(Integer id, String name, String slug) {
    }
}
