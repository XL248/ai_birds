package com.eco.bird.ai;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice(assignableTypes = AiController.class)
public class AiExceptionHandler {
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> invalidImage(IllegalArgumentException exception) {
        return ResponseEntity.badRequest()
                .body(Map.of("success", false, "message", exception.getMessage()));
    }

    @ExceptionHandler(AiServiceException.class)
    public ResponseEntity<Map<String, Object>> unavailable(AiServiceException exception) {
        return ResponseEntity.status(503)
                .body(Map.of("success", false, "message", exception.getMessage()));
    }

    @ExceptionHandler(AiRateLimitException.class)
    public ResponseEntity<Map<String, Object>> rateLimited(
            AiRateLimitException exception) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", false);
        body.put("message", exception.getMessage());
        body.put("retryAfterSeconds", exception.retryAfterSeconds());
        return ResponseEntity.status(429)
                .header("Retry-After", String.valueOf(exception.retryAfterSeconds()))
                .body(body);
    }
}
