package com.eco.bird.ai;

import com.eco.bird.ai.avatar.AvatarController;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * AI 相关接口的统一错误出口。
 *
 * <p>覆盖识图/对话、看板透传代理与头像接口：这三处都会抛
 * {@link IllegalArgumentException}（参数/文件校验）与 {@link AiServiceException}
 * （侧车不可用），若只拦 {@link AiController}，其余会落成默认 500。</p>
 */
@RestControllerAdvice(assignableTypes = {
        AiController.class,
        AvatarController.class
})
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
