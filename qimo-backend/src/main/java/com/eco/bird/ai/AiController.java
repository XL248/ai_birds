package com.eco.bird.ai;

import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiController {
    private final BirdAiService birdAiService;
    private final AiFeedbackService feedbackService;

    @PostMapping(value = "/identify", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('ai.identify')")
    public ResponseEntity<AiIdentifyResponse> identify(
            @RequestParam("file") MultipartFile file,
            HttpSession session) {
        if (session.getAttribute("userId") == null) {
            return ResponseEntity.status(401).build();
        }
        return ResponseEntity.ok(birdAiService.identify(
                (Integer) session.getAttribute("userId"), file));
    }

    @GetMapping("/status")
    @PreAuthorize("hasAuthority('admin.console.access')")
    public ResponseEntity<?> status() {
        return ResponseEntity.ok(birdAiService.health());
    }

    @PostMapping("/feedback")
    @PreAuthorize("hasAuthority('ai.identify')")
    public ResponseEntity<?> feedback(
            @RequestBody AiFeedbackRequest request,
            HttpSession session) {
        Integer userId = (Integer) session.getAttribute("userId");
        if (userId == null) {
            return ResponseEntity.status(401).build();
        }
        feedbackService.submit(userId, request);
        return ResponseEntity.ok(Map.of("success", true, "message", "反馈已保存"));
    }
}
