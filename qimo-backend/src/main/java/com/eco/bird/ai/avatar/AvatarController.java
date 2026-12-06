package com.eco.bird.ai.avatar;

import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.Duration;
import java.util.Map;

/**
 * 头像接口，对照 birdAI 的 {@code /api/avatar}、{@code /api/avatar/img} 实现。
 */
@RestController
@RequestMapping("/api/ai/avatar")
@RequiredArgsConstructor
public class AvatarController {
    private final AvatarService avatarService;

    /** 读取当前头像参数。 */
    @GetMapping
    public ResponseEntity<Map<String, Object>> load() {
        return ResponseEntity.ok(Map.of("success", true, "data", avatarService.load()));
    }

    /** 保存头像参数（位置、缩放、emoji 字符）。 */
    @PutMapping
    @PreAuthorize("hasAuthority('ai.chat')")
    public ResponseEntity<Map<String, Object>> save(@RequestBody AvatarState state) {
        AvatarState saved = avatarService.save(state);
        String ai = AvatarService.imageUrl("ai", saved.ai().v());
        String me = AvatarService.imageUrl("me", saved.me().v());
        return ResponseEntity.ok(Map.of("success", true, "data", saved, "urls", Map.of("ai", ai, "me", me)));
    }

    /** 上传替换头像图片。 */
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('ai.chat')")
    public ResponseEntity<Map<String, Object>> upload(@RequestParam("side") String side,
                                                      @RequestParam("file") MultipartFile file) {
        AvatarState saved = avatarService.upload(side, file);
        return ResponseEntity.ok(Map.of("success", true, "data", saved));
    }

    /** 输出头像图片，供 img 标签直接引用。 */
    @GetMapping("/img")
    public ResponseEntity<byte[]> image(@RequestParam(value = "side", defaultValue = "ai") String side) {
        byte[] raw = avatarService.readImage(side);
        if (raw == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_JPEG)
                .cacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic())
                .body(raw);
    }
}
