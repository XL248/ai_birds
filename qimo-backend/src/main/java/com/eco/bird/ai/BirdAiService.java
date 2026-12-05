package com.eco.bird.ai;

import com.eco.bird.birdcatalog.BirdCatalogService;
import com.eco.bird.birdcatalog.BirdItem;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
public class BirdAiService {
    private final BirdCatalogService birdCatalogService;
    private final ObjectMapper objectMapper;
    private final AiFeedbackService feedbackService;
    private final RestTemplate restTemplate;
    /** 追问接口会同步等待对话侧车（侧车内部 timeout=150s），单独的实例避免 60s 截断。 */
    private final RestTemplate askRestTemplate;
    private final boolean enabled;
    private final String baseUrl;
    private final long maxFileSize;
    private volatile Set<String> cachedClassNames = Set.of();
    private volatile long classCacheExpiresAt = 0;

    public BirdAiService(
            BirdCatalogService birdCatalogService,
            ObjectMapper objectMapper,
            AiFeedbackService feedbackService,
            @Value("${app.ai.enabled:true}") boolean enabled,
            @Value("${app.ai.image-base-url:http://127.0.0.1:8000}") String baseUrl,
            @Value("${app.ai.connect-timeout-ms:2000}") int connectTimeout,
            @Value("${app.ai.read-timeout-ms:10000}") int readTimeout,
            @Value("${app.ai.ask-read-timeout-ms:180000}") int askReadTimeout,
            @Value("${app.ai.max-file-size:10485760}") long maxFileSize) {
        this.birdCatalogService = birdCatalogService;
        this.objectMapper = objectMapper;
        this.feedbackService = feedbackService;
        this.enabled = enabled;
        this.baseUrl = baseUrl.replaceAll("/+$", "");
        this.maxFileSize = maxFileSize;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectTimeout);
        factory.setReadTimeout(readTimeout);
        this.restTemplate = new RestTemplate(factory);
        SimpleClientHttpRequestFactory askFactory = new SimpleClientHttpRequestFactory();
        askFactory.setConnectTimeout(connectTimeout);
        askFactory.setReadTimeout(askReadTimeout);
        this.askRestTemplate = new RestTemplate(askFactory);
    }

    public AiIdentifyResponse identify(Integer userId, MultipartFile file) {
        if (!enabled) {
            throw new AiServiceException("AI 识别功能未启用");
        }
        validate(file);
        String requestId = UUID.randomUUID().toString();
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.parseMediaType(file.getContentType()));
            ResponseEntity<Map> response = restTemplate.postForEntity(
                    baseUrl + "/api/ai/identify",
                    new HttpEntity<>(file.getBytes(), headers),
                    Map.class);
            AiIdentifyResponse result = normalize(requestId, response.getBody());
            feedbackService.recordRequest(userId, result);
            log.info("AI identify user={} request={} status={} latencyMs={}",
                    userId, requestId, result.status(), result.latencyMs());
            return result;
        } catch (ResourceAccessException exception) {
            log.warn("AI sidecar request failed: {}", exception.getMessage());
            throw new AiServiceException("AI 识别服务暂时不可用，请稍后重试", exception);
        } catch (HttpStatusCodeException exception) {
            log.warn("AI sidecar returned {}: {}",
                    exception.getStatusCode(), exception.getResponseBodyAsString());
            throw new AiServiceException(readSidecarError(exception), exception);
        } catch (IOException exception) {
            throw new IllegalArgumentException("无法读取上传图片");
        }
    }

    /**
     * 转发「按鸟名追问」到识图服务（对应 birdAI 的 /api/ai/ask）。
     *
     * @param question 用户问题
     * @param sci 学名，可为空
     * @return 侧车原始 JSON
     */
    public Map<String, Object> ask(String question, String sci) {
        if (!enabled) {
            throw new AiServiceException("AI 服务未启用");
        }
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(new MediaType(MediaType.APPLICATION_JSON, java.nio.charset.StandardCharsets.UTF_8));
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("question", question);
            if (sci != null && !sci.isBlank()) {
                payload.put("sci", sci);
            }
            String json;
            try {
                json = objectMapper.writeValueAsString(payload);
            } catch (com.fasterxml.jackson.core.JsonProcessingException exception) {
                throw new AiServiceException("AI 问答请求序列化失败", exception);
            }
            ResponseEntity<Map> response = askRestTemplate.postForEntity(
                    baseUrl + "/api/ai/ask",
                    new HttpEntity<>(json, headers),
                    Map.class);
            log.info("AI ask question={} status={}", question, response.getStatusCode());
            return response.getBody() == null ? Map.of() : response.getBody();
        } catch (ResourceAccessException exception) {
            log.warn("AI ask sidecar failed: {}", exception.getMessage());
            throw new AiServiceException("AI 问答服务暂时不可用，请稍后重试", exception);
        } catch (HttpStatusCodeException exception) {
            log.warn("AI ask sidecar returned {}: {}",
                    exception.getStatusCode(), exception.getResponseBodyAsString());
            throw new AiServiceException(readSidecarError(exception), exception);
        }
    }

    /**
     * 读取训练看板状态（对应 birdAI 的 /api/train/status）。
     *
     * @return 侧车原始 JSON
     */
    public Map<String, Object> trainStatus() {
        return fetchSidecarJson("/api/train/status");
    }

    /**
     * 读取训练看板指标（对应 birdAI 的 /api/train/metrics）。
     *
     * @return 侧车原始 JSON
     */
    public Map<String, Object> trainMetrics() {
        return fetchSidecarJson("/api/train/metrics");
    }

    private Map<String, Object> fetchSidecarJson(String path) {
        if (!enabled) {
            throw new AiServiceException("AI 服务未启用");
        }
        try {
            Map response = restTemplate.getForObject(baseUrl + path, Map.class);
            return response == null ? Map.of() : response;
        } catch (ResourceAccessException exception) {
            throw new AiServiceException("AI 服务暂时不可用，请稍后重试", exception);
        } catch (HttpStatusCodeException exception) {
            throw new AiServiceException(readSidecarError(exception), exception);
        }
    }

    public List<AiClassRecord> fetchClassCatalog() {
        if (!enabled) {
            throw new AiServiceException("AI 识别功能未启用");
        }
        try {
            String raw = restTemplate.getForObject(baseUrl + "/api/ai/classes", String.class);
            Map body = raw == null || raw.isBlank() ? Map.of() : objectMapper.readValue(raw, Map.class);
            if (!Boolean.TRUE.equals(body.get("success"))) {
                throw new AiServiceException("AI 类别目录尚未就绪");
            }
            List<AiClassRecord> records = new ArrayList<>();
            for (Map item : listOfMaps(body.get("data"))) {
                Integer index = (int) number(item.get("idx"));
                String scientificName = string(
                        item.getOrDefault("sci", item.get("class_name")), "");
                if (scientificName.isBlank()) {
                    continue;
                }
                records.add(new AiClassRecord(
                        index,
                        string(item.get("class_name"), scientificName),
                        scientificName,
                        string(item.get("zh"), scientificName.replace('_', ' ')),
                        string(item.get("en"), scientificName.replace('_', ' ')),
                        string(item.get("order"), ""),
                        string(item.get("family"), ""),
                        listOfStrings(item.get("aliases"))));
            }
            return records;
        } catch (AiServiceException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new AiServiceException("无法读取 AI 类别目录", exception);
        }
    }

    public Map health() {
        if (!enabled) {
            return Map.of("success", true, "enabled", false,
                    "ready", false, "message", "AI 识别功能未启用");
        }
        try {
            String body = restTemplate.getForObject(baseUrl + "/health", String.class);
            Map payload = body == null || body.isBlank()
                    ? Map.of()
                    : objectMapper.readValue(body, Map.class);
            return Map.of(
                    "success", true,
                    "enabled", true,
                    "ready", Boolean.TRUE.equals(payload.get("model_ready")),
                    "sidecarStatus", safeHealthValue(payload.get("status"), "unknown"),
                    "modelError", safeHealthValue(payload.get("model_error"), ""));
        } catch (Exception exception) {
            log.warn("AI health check failed: {}", exception.getMessage());
            return Map.of(
                    "success", true,
                    "enabled", true,
                    "ready", false,
                    "sidecarStatus", "offline",
                    "message", "AI sidecar 无法连接");
        }
    }

    public Set<String> modelScientificNames() {
        long now = System.currentTimeMillis();
        if (now < classCacheExpiresAt && !cachedClassNames.isEmpty()) {
            return cachedClassNames;
        }
        synchronized (this) {
            now = System.currentTimeMillis();
            if (now < classCacheExpiresAt && !cachedClassNames.isEmpty()) {
                return cachedClassNames;
            }
            try {
                String raw = restTemplate.getForObject(baseUrl + "/api/ai/classes", String.class);
                Map body = raw == null ? Map.of() : objectMapper.readValue(raw, Map.class);
                List<Map> classes = listOfMaps(body.get("data"));
                Set<String> names = new HashSet<>();
                for (Map item : classes) {
                    String name = string(
                            item.getOrDefault("class_name",
                                    item.getOrDefault("sci", "")), "");
                    if (!name.isBlank()) {
                        names.add(name.replace('_', ' '));
                    }
                }
                cachedClassNames = Set.copyOf(names);
                classCacheExpiresAt = now + 10 * 60 * 1000;
            } catch (Exception exception) {
                log.debug("Unable to load AI class names: {}", exception.getMessage());
                classCacheExpiresAt = now + 30 * 1000;
            }
            return cachedClassNames;
        }
    }

    private void validate(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("请选择一张鸟类图片");
        }
        if (file.getSize() > maxFileSize) {
            throw new IllegalArgumentException(
                    "图片不能超过 " + (maxFileSize / 1024 / 1024) + " MB");
        }
        String contentType = file.getContentType();
        if (contentType == null || !Set.of(
                "image/jpeg", "image/png", "image/webp").contains(contentType)) {
            throw new IllegalArgumentException("仅支持 JPEG、PNG 或 WebP 图片");
        }
    }

    private AiIdentifyResponse normalize(String requestId, Map body) {
        if (body == null || !Boolean.TRUE.equals(body.get("success"))) {
            throw new AiServiceException("AI 识别失败，请更换图片后重试");
        }
        Map data = map(body.get("data"));
        Map top1 = map(data.get("top1"));
        List<Map> rawCandidates = listOfMaps(data.get("candidates"));
        List<AiBirdCandidate> candidates = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        addCandidate(candidates, seen, top1, String.valueOf(data.getOrDefault("mode", "整图")));
        for (Map raw : rawCandidates) {
            addCandidate(candidates, seen, raw, string(raw.get("region"), "整图"));
            if (candidates.size() >= 3) {
                break;
            }
        }
        List<AiFamilyCandidate> familyCandidates = new ArrayList<>();
        Set<String> seenFamilies = new HashSet<>();
        addFamily(familyCandidates, seenFamilies, map(data.get("family_top1")));
        for (Map raw : listOfMaps(data.get("family_top3"))) {
            addFamily(familyCandidates, seenFamilies, raw);
        }
        String status = string(data.get("status"), "unknown");
        String message = switch (status) {
            case "ok" -> "识别完成，请确认结果";
            case "multi" -> "照片中可能有多只鸟，请选择目标物种";
            default -> "暂时无法确定，请尝试鸟体完整、光线充足的照片";
        };
        return new AiIdentifyResponse(
                requestId,
                status,
                message,
                string(data.get("model"), "birds.onnx"),
                number(data.get("threshold")),
                (int) number(data.get("latency_ms")),
                Boolean.TRUE.equals(data.get("is_multi")),
                candidates,
                familyCandidates,
                listOfStrings(data.get("knowledge_facts")),
                listOfStrings(data.get("images")).stream()
                        .map(this::publicReferenceImage)
                        .toList());
    }

    private void addFamily(
            List<AiFamilyCandidate> families,
            Set<String> seen,
            Map raw) {
        String family = string(raw.get("family"), "");
        if (family.isBlank() || !seen.add(family)) {
            return;
        }
        families.add(new AiFamilyCandidate(
                family,
                number(raw.get("prob")),
                string(raw.get("best_species"), ""),
                number(raw.get("best_prob"))));
    }

    private void addCandidate(
            List<AiBirdCandidate> candidates,
            Set<String> seen,
            Map raw,
            String region) {
        String scientificName = string(raw.get("sci"), "");
        if (scientificName.isBlank() || !seen.add(scientificName)) {
            return;
        }
        BirdItem bird = birdCatalogService.findByScientificName(scientificName);
        candidates.add(new AiBirdCandidate(
                bird != null,
                bird == null ? null : bird.id(),
                bird == null ? null : bird.slug(),
                bird == null ? string(raw.get("zh"), scientificName) : bird.commonName(),
                bird == null ? scientificName.replace('_', ' ')
                        : bird.scientificName(),
                bird == null ? string(raw.get("en"), "") : bird.englishName(),
                bird == null ? string(raw.get("order"), "") : bird.orderName(),
                bird == null ? string(raw.get("family"), "") : bird.familyName(),
                number(raw.get("prob")),
                region,
                bird));
    }

    private String readSidecarError(HttpStatusCodeException exception) {
        String raw = exception.getResponseBodyAsString();
        if (raw != null && raw.contains("\"message\"")) {
            int start = raw.indexOf("\"message\"");
            int colon = raw.indexOf(':', start);
            int firstQuote = raw.indexOf('"', colon + 1);
            int secondQuote = raw.indexOf('"', firstQuote + 1);
            if (firstQuote >= 0 && secondQuote > firstQuote) {
                return raw.substring(firstQuote + 1, secondQuote);
            }
        }
        return "AI 识别服务返回错误";
    }

    @SuppressWarnings("unchecked")
    private Map map(Object value) {
        return value instanceof Map ? (Map) value : Map.of();
    }

    @SuppressWarnings("unchecked")
    private List<Map> listOfMaps(Object value) {
        return value instanceof List ? (List<Map>) value : List.of();
    }

    @SuppressWarnings("unchecked")
    private List<String> listOfStrings(Object value) {
        if (!(value instanceof List<?> list)) {
            return List.of();
        }
        return list.stream()
                .filter(item -> item != null && !String.valueOf(item).isBlank())
                .map(String::valueOf)
                .toList();
    }

    private String publicReferenceImage(String path) {
        if (path.startsWith("http://") || path.startsWith("https://")) {
            return path;
        }
        String relative = path.startsWith("images/")
                ? path.substring("images/".length())
                : path;
        return "/api/ai/reference-images/" + relative.replace('\\', '/');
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

    private String safeHealthValue(Object value, String fallback) {
        return value == null ? fallback : String.valueOf(value);
    }
}
