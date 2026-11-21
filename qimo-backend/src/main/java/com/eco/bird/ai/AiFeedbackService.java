package com.eco.bird.ai;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

@Service
@RequiredArgsConstructor
public class AiFeedbackService {
    private final NamedParameterJdbcTemplate jdbc;

    @Transactional
    public void recordRequest(Integer userId, AiIdentifyResponse response) {
        AiBirdCandidate top = response.candidates().isEmpty()
                ? null
                : response.candidates().get(0);
        jdbc.update("""
                INSERT INTO ai_identification_request
                  (request_id, user_id, status, predicted_scientific, predicted_name,
                   model_version, threshold, latency_ms)
                VALUES
                  (:requestId, :userId, :status, :scientific, :name,
                   :modelVersion, :threshold, :latency)
                """,
                new MapSqlParameterSource()
                        .addValue("requestId", response.requestId())
                        .addValue("userId", userId)
                        .addValue("status", response.status())
                        .addValue("scientific", top == null ? "" : top.scientificName())
                        .addValue("name", top == null ? "" : top.commonName())
                        .addValue("modelVersion", response.modelVersion())
                        .addValue("threshold", response.threshold())
                        .addValue("latency", response.latencyMs()));
    }

    @Transactional
    public void submit(Integer userId, AiFeedbackRequest request) {
        if (request == null || request.requestId() == null || request.requestId().isBlank()) {
            throw new IllegalArgumentException("缺少识别请求编号");
        }
        String result = request.result() == null
                ? ""
                : request.result().trim().toUpperCase();
        if (!Set.of("CORRECT", "WRONG", "UNKNOWN").contains(result)) {
            throw new IllegalArgumentException("识别反馈类型不正确");
        }
        Integer owned = jdbc.queryForObject("""
                SELECT COUNT(*) FROM ai_identification_request
                WHERE request_id = :requestId AND user_id = :userId
                """,
                new MapSqlParameterSource()
                        .addValue("requestId", request.requestId())
                        .addValue("userId", userId),
                Integer.class);
        if (owned == null || owned == 0) {
            throw new IllegalArgumentException("识别请求不存在");
        }
        jdbc.update("""
                INSERT INTO ai_identification_feedback
                  (request_id, user_id, result, selected_scientific, selected_species_id)
                VALUES
                  (:requestId, :userId, :result, :scientific, :speciesId)
                ON DUPLICATE KEY UPDATE
                  result = VALUES(result),
                  selected_scientific = VALUES(selected_scientific),
                  selected_species_id = VALUES(selected_species_id),
                  created_at = CURRENT_TIMESTAMP
                """,
                new MapSqlParameterSource()
                        .addValue("requestId", request.requestId())
                        .addValue("userId", userId)
                        .addValue("result", result)
                        .addValue("scientific",
                                request.selectedScientificName() == null
                                        ? "" : request.selectedScientificName())
                        .addValue("speciesId", request.selectedSpeciesId()));
    }
}
