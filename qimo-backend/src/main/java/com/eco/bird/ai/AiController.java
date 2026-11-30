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
