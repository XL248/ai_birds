package com.eco.bird.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;
import org.springframework.http.client.SimpleClientHttpRequestFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;

@Slf4j
@Service
public class BirdChatAiService {
    private final ObjectMapper objectMapper;
    private final RestTemplate restTemplate;
    private final boolean enabled;
    private final String baseUrl;
    private final int maxQuestionLength;
    private final BirdChatRateLimiter rateLimiter;
    private final Semaphore inferenceSlot = new Semaphore(1);
    private final Map<Integer, String> lastBirdByUser = new ConcurrentHashMap<>();

    public BirdChatAiService(
            ObjectMapper objectMapper,
            @Value("${app.ai.chat-enabled:true}") boolean enabled,
            @Value("${app.ai.chat-base-url:http://127.0.0.1:8101}") String baseUrl,
            @Value("${app.ai.chat-connect-timeout-ms:3000}") int connectTimeout,
            @Value("${app.ai.chat-read-timeout-ms:180000}") int readTimeout,
            @Value("${app.ai.chat-max-question-length:500}") int maxQuestionLength,
            BirdChatRateLimiter rateLimiter) {
        this.objectMapper = objectMapper;
        this.enabled = enabled;
        this.baseUrl = baseUrl.replaceAll("/+$", "");
        this.maxQuestionLength = maxQuestionLength;
        this.rateLimiter = rateLimiter;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectTimeout);
        factory.setReadTimeout(readTimeout);
        this.restTemplate = new RestTemplate(factory);
    }

    public AiChatResponse chat(Integer userId, AiChatRequest request) {
        if (!enabled) {
            throw new AiServiceException("鸟类对话功能未启用");
        }
        String question = request.question() == null ? "" : request.question().strip();
        if (question.isBlank()) {
            throw new IllegalArgumentException("问题不能为空");
        }
        if (question.length() > maxQuestionLength) {
            throw new IllegalArgumentException("问题不能超过 " + maxQuestionLength + " 个字符");
        }
        if (!inferenceSlot.tryAcquire()) {
            throw new AiServiceException("恋恋正在回答上一个问题，请稍后再试");
        }
        try {
            rateLimiter.acquire(userId);
            String contextName = firstNonBlank(
                    request.commonName(),
                    request.scientificName() == null
                            ? null
                            : request.scientificName().replace('_', ' '),
                    lastBirdByUser.get(userId));
            String contextualQuestion = contextualize(question, contextName);
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            String body = objectMapper.writeValueAsString(Map.of("question", contextualQuestion));
            String raw = restTemplate.postForObject(
                    baseUrl + "/api/chat",
                    new HttpEntity<>(body, headers),
                    String.class);
            Map payload = raw == null || raw.isBlank() ? Map.of() : objectMapper.readValue(raw, Map.class);
            if (!Boolean.TRUE.equals(payload.get("ok"))) {
                throw new AiServiceException(string(payload.get("error"), "鸟类对话服务返回错误"));
            }
            List<AiChatBird> birds = new ArrayList<>();
            for (Map bird : listOfMaps(payload.get("birds"))) {
                birds.add(new AiChatBird(
                        string(bird.get("zh"), ""),
                        string(bird.get("sci"), ""),
                        number(bird.get("prob")),
                        string(bird.get("src"), "")));
            }
            if (!birds.isEmpty() && !birds.get(0).commonName().isBlank()) {
                lastBirdByUser.put(userId, birds.get(0).commonName());
            }
            AiChatResponse response = new AiChatResponse(
                    string(payload.get("reply"), "恋恋暂时没有想到怎么回答。"),
                    List.copyOf(birds),
                    string(payload.get("mode"), "chat"),
                    (int) number(payload.get("ms")));
            log.info("AI chat user={} mode={} latencyMs={}",
                    userId, response.mode(), response.latencyMs());
            return response;
        } catch (AiServiceException exception) {
            throw exception;
        } catch (AiRateLimitException exception) {
            throw exception;
        } catch (ResourceAccessException exception) {
            log.warn("AI chat service unavailable: {}", exception.getMessage());
            throw new AiServiceException("鸟类对话服务暂时不可用，请稍后重试", exception);
        } catch (HttpStatusCodeException exception) {
            throw new AiServiceException(readSidecarError(exception), exception);
        } catch (Exception exception) {
            throw new AiServiceException("鸟类对话失败，请稍后重试", exception);
        } finally {
            inferenceSlot.release();
        }
    }

    public Map<String, Object> health() {
        if (!enabled) {
            return Map.of("success", true, "enabled", false, "ready", false);
        }
        try {
            Map payload = restTemplate.getForObject(baseUrl + "/health", Map.class);
            return Map.of(
                    "success", true,
                    "enabled", true,
                    "ready", payload != null && Boolean.TRUE.equals(payload.get("model_ready")),
                    "knowledgeEntries", payload == null ? 0 : payload.getOrDefault("kb", 0),
                    "device", payload == null
                            ? "cpu"
                            : string(payload.get("device"), "cpu"),
                    "busy", inferenceSlot.availablePermits() == 0);
        } catch (Exception exception) {
            return Map.of(
                    "success", true,
                    "enabled", true,
                    "ready", false,
                    "busy", inferenceSlot.availablePermits() == 0,
                    "message", "鸟类对话服务无法连接");
        }
    }

    private String contextualize(String question, String contextName) {
        if (contextName == null || contextName.isBlank()) {
            return question;
        }
        if (question.contains(contextName)) {
            return question;
        }
        if (question.matches(".*(它|这只|这种|这个鸟|刚才|上个).*")) {
            return contextName + "，" + question;
        }
        return question;
    }

    private String readSidecarError(HttpStatusCodeException exception) {
        String raw = exception.getResponseBodyAsString();
        try {
            Map payload = objectMapper.readValue(raw, Map.class);
            return string(payload.get("error"), "鸟类对话服务返回错误");
        } catch (Exception ignored) {
            return "鸟类对话服务返回错误";
        }
    }

    @SuppressWarnings("unchecked")
    private List<Map> listOfMaps(Object value) {
        return value instanceof List ? (List<Map>) value : List.of();
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    private String string(Object value, String fallback) {
        return value == null ? fallback : String.valueOf(value);
    }

    private double number(Object value) {
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        try {
            return value == null ? 0 : Double.parseDouble(String.valueOf(value));
        } catch (NumberFormatException exception) {
            return 0;
        }
    }
}
