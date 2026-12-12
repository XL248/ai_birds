package com.eco.bird.birdcatalog;

import com.eco.bird.security.CurrentUserProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 个人内容中心：只返回当前登录用户自己的东西。
 */
@RestController
@RequestMapping("/api/my")
@RequiredArgsConstructor
public class MyContentController {
    private final BirdPhotoService birdPhotoService;
    private final CurrentUserProvider currentUserProvider;

    @GetMapping("/photos")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, Object>> myPhotos(
            @RequestParam(defaultValue = "60") int limit,
            Authentication authentication) {
        Integer userId = currentUserProvider.requireUserId(authentication);
        List<BirdPhotoItem> photos = birdPhotoService.mineAll(userId, limit);
        long pending = photos.stream().filter(p -> "PENDING".equals(p.reviewStatus())).count();
        return ResponseEntity.ok(Map.of(
                "success", true,
                "photos", photos,
                "total", photos.size(),
                "pending", pending));
    }
}
