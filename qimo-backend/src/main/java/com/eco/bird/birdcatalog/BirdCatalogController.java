package com.eco.bird.birdcatalog;

import com.eco.bird.security.CurrentUserProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/birds")
@RequiredArgsConstructor
public class BirdCatalogController {
    private final BirdCatalogService birdCatalogService;
    private final BirdPhotoService birdPhotoService;
    private final CurrentUserProvider currentUserProvider;

    @GetMapping
    public ResponseEntity<Map<String, Object>> search(
            @RequestParam(required = false) String q,
            @RequestParam(name = "order", required = false) String order,
            @RequestParam(required = false) Integer family,
            @RequestParam(required = false) String habitat,
            @RequestParam(required = false) String protection,
            @RequestParam(required = false) String residency,
            @RequestParam(defaultValue = "false") boolean representative,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "24") int size) {
        BirdSearchResponse result = birdCatalogService.search(
                q, order, family, habitat, protection, residency,
                representative, page, size);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "items", result.items(),
                "total", result.total(),
                "page", result.page(),
                "size", result.size(),
                "totalPages", result.totalPages(),
                "facets", result.facets()));
    }

    @GetMapping("/{slug}")
    public ResponseEntity<Map<String, Object>> detail(@PathVariable String slug) {
        BirdItem item = birdCatalogService.findBySlug(slug);
        if (item == null) {
            return ResponseEntity.status(404)
                    .body(Map.of("success", false, "message", "未找到该鸟类"));
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", true);
        body.put("bird", item);
        body.put("article", birdCatalogService.findArticle(item.id()));
        return ResponseEntity.ok(body);
    }

    @GetMapping("/{slug}/photos")
    public ResponseEntity<Map<String, Object>> photos(
            @PathVariable String slug,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "24") int size) {
        BirdPhotoPage result = birdPhotoService.publicGallery(slug, page, size);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "page", result));
    }

    @PostMapping(
            value = "/{speciesId}/photos",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('social.checkin')")
    public ResponseEntity<Map<String, Object>> uploadPhoto(
            @PathVariable Integer speciesId,
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false) String caption,
            @RequestParam(required = false) String photographer,
            Authentication authentication) {
        Integer userId = currentUserProvider.requireUserId(authentication);
        boolean manager = authentication.getAuthorities().stream()
                .anyMatch(authority ->
                        "bird.catalog.manage".equals(authority.getAuthority()));
        BirdPhotoItem photo = birdPhotoService.upload(
                userId, speciesId, file, caption, photographer, manager);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", manager
                        ? "官方图集照片已上传"
                        : "照片已提交，审核通过后进入公开图集",
                "photo", photo));
    }

    @DeleteMapping("/{speciesId}/photos/{photoId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, Object>> deletePhoto(
            @PathVariable Integer speciesId,
            @PathVariable Long photoId,
            Authentication authentication) {
        Integer userId = currentUserProvider.requireUserId(authentication);
        boolean manager = authentication.getAuthorities().stream()
                .anyMatch(authority ->
                        "bird.catalog.manage".equals(authority.getAuthority()));
        boolean deleted = birdPhotoService.delete(photoId, speciesId, userId, manager);
        return ResponseEntity.ok(Map.of(
                "success", deleted,
                "message", deleted ? "照片已删除" : "照片不存在"));
    }
    @GetMapping("/{speciesId}/photos/mine")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, Object>> myPhotos(
            @PathVariable Integer speciesId,
            Authentication authentication) {
        Integer userId = currentUserProvider.requireUserId(authentication);
        List<BirdPhotoItem> photos = birdPhotoService.mine(speciesId, userId);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "photos", photos,
                "total", photos.size()));
    }

    @PutMapping("/{speciesId}/photos/{photoId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, Object>> updatePhoto(
            @PathVariable Integer speciesId,
            @PathVariable Long photoId,
            @RequestBody Map<String, String> body,
            Authentication authentication) {
        Integer userId = currentUserProvider.requireUserId(authentication);
        boolean manager = authentication.getAuthorities().stream()
                .anyMatch(authority ->
                        "bird.catalog.manage".equals(authority.getAuthority()));
        BirdPhotoItem photo = birdPhotoService.updateMeta(
                photoId,
                speciesId,
                userId,
                manager,
                body.get("caption"),
                body.get("photographer"));
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "照片信息已更新",
                "photo", photo));
    }

    @GetMapping("/random")
    public ResponseEntity<Map<String, Object>> random(
            @RequestParam(name = "count", defaultValue = "48") int count) {
        List<BirdItem> items = birdCatalogService.randomBirds(count);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "items", items));
    }
}
