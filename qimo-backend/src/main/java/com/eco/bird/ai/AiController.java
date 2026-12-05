package com.eco.bird.ai;

import com.eco.bird.security.CurrentUserProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiController {
    private final BirdAiService birdAiService;
    private final BirdChatAiService chatAiService;
    private final AiFeedbackService feedbackService;
    private final AiCatalogService catalogService;
    private final CurrentUserProvider currentUserProvider;

    @PostMapping(value = "/identify", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('ai.identify')")
    public ResponseEntity<AiIdentifyResponse> identify(
            @RequestParam("file") MultipartFile file,
            Authentication authentication) {
        return ResponseEntity.ok(birdAiService.identify(
                currentUserProvider.requireUserId(authentication), file));
    }

    /**
     * 按鸟名追问（对应 birdAI 的 /api/ai/ask）。
     *
     * @param body 含 question 与可选 sci
     * @return 侧车原始 JSON
     */
    @PostMapping("/ask")
    @PreAuthorize("hasAuthority('ai.chat')")
    public ResponseEntity<Map<String, Object>> ask(@RequestBody Map<String, Object> body) {
        String question = body.get("question") == null ? "" : body.get("question").toString();
        String sci = body.get("sci") == null ? null : body.get("sci").toString();
        return ResponseEntity.ok(birdAiService.ask(question, sci));
    }

    /**
     * 训练看板状态。
     *
     * @return 侧车原始 JSON
     */
    @GetMapping("/train/status")
    @PreAuthorize("hasAuthority('ai.identify')")
    public ResponseEntity<Map<String, Object>> trainStatus() {
        return ResponseEntity.ok(birdAiService.trainStatus());
    }

    /**
     * 训练看板指标。
     *
     * @return 侧车原始 JSON
     */
    @GetMapping("/train/metrics")
    @PreAuthorize("hasAuthority('ai.identify')")
    public ResponseEntity<Map<String, Object>> trainMetrics() {
        return ResponseEntity.ok(birdAiService.trainMetrics());
    }

    /**
     * 返回侧车的完整类别目录（1362 类），与 birdAI 的 /api/ai/classes 一致。
     *
     * @return 类别记录列表
     */
    @GetMapping("/classes")
    @PreAuthorize("hasAuthority('ai.identify')")
    public List<AiClassRecord> classes() {
        return birdAiService.fetchClassCatalog();
    }

    @GetMapping("/status")
    @PreAuthorize("hasAnyAuthority('admin.console.access', 'bird.catalog.manage')")
    public ResponseEntity<?> status() {
        Map<String, Object> image = birdAiService.health();
        Map<String, Object> chat = chatAiService.health();
        Map<String, Object> catalog = catalogService.stats();
        boolean ready = Boolean.TRUE.equals(image.get("ready"))
                && Boolean.TRUE.equals(chat.get("ready"));
        return ResponseEntity.ok(Map.of(
                "success", true,
                "ready", ready,
                "checkedAt", Instant.now().toString(),
                "image", image,
                "chat", chat,
                "catalog", catalog));
    }

    @PostMapping("/chat")
    @PreAuthorize("hasAuthority('ai.chat')")
    public ResponseEntity<AiChatResponse> chat(
            @RequestBody AiChatRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(chatAiService.chat(
                currentUserProvider.requireUserId(authentication), request));
    }

    @GetMapping("/catalog/stats")
    @PreAuthorize("hasAuthority('admin.console.access')")
    public ResponseEntity<?> catalogStats() {
        return ResponseEntity.ok(Map.of("success", true, "stats", catalogService.stats()));
    }

    @PostMapping("/catalog/sync")
    @PreAuthorize("hasAuthority('bird.catalog.manage')")
    public ResponseEntity<?> syncCatalog() {
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "AI 类别目录已同步",
                "stats", catalogService.syncFromSidecar()));
    }

    @PostMapping("/feedback")
    @PreAuthorize("hasAuthority('ai.identify')")
    public ResponseEntity<?> feedback(
            @RequestBody AiFeedbackRequest request,
            Authentication authentication) {
        Integer userId = currentUserProvider.requireUserId(authentication);
        feedbackService.submit(userId, request);
        return ResponseEntity.ok(Map.of("success", true, "message", "反馈已保存"));
    }
}
