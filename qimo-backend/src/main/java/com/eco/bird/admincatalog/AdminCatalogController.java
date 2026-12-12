package com.eco.bird.admincatalog;

import com.eco.bird.ai.BirdAiService;
import com.eco.bird.ai.AiCatalogService;
import com.eco.bird.birdcatalog.BirdPhotoItem;
import com.eco.bird.birdcatalog.BirdPhotoService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/catalog")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('bird.catalog.manage')")
public class AdminCatalogController {
    private final AdminCatalogService catalogService;
    private final BirdAiService birdAiService;
    private final AiCatalogService aiCatalogService;
    private final AiCatalogReviewService reviewService;
    private final BirdPhotoService birdPhotoService;

    @GetMapping("/species")
    public ResponseEntity<?> species(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "false") boolean missingImage) {
        return ResponseEntity.ok(Map.of(
                "success", true,
                "items", catalogService.list(q, missingImage),
                "modelAvailable", !birdAiService.modelScientificNames().isEmpty(),
                "aiCatalog", aiCatalogService.stats()));
    }

    @PostMapping("/species/{id}/image")
    public ResponseEntity<?> updateImage(
            @PathVariable Integer id,
            @RequestParam("file") MultipartFile file) {
        String url = catalogService.updateImage(id, file);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "物种主图已更新",
                "url", url));
    }

    @GetMapping("/ai-classes")
    public ResponseEntity<?> aiClasses(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "PENDING") String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "15") int size) {
        return ResponseEntity.ok(Map.of(
                "success", true,
                "page", reviewService.list(q, status, page, size)));
    }

    @PostMapping("/ai-classes/{id}/import")
    public ResponseEntity<?> importAiClass(@PathVariable Integer id) {
        AiCatalogReviewResult result = reviewService.importSpecies(id);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", result.message(),
                "result", result));
    }

    @PostMapping("/ai-classes/{id}/ignore")
    public ResponseEntity<?> ignoreAiClass(
            @PathVariable Integer id,
            @RequestParam(required = false) String note) {
        AiCatalogReviewResult result = reviewService.ignore(id, note);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", result.message(),
                "result", result));
    }

    @PostMapping("/ai-classes/{id}/restore")
    public ResponseEntity<?> restoreAiClass(@PathVariable Integer id) {
        AiCatalogReviewResult result = reviewService.restore(id);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", result.message(),
                "result", result));
    }

    @GetMapping("/photos")
    public ResponseEntity<?> photos(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "PENDING") String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "15") int size) {
        return ResponseEntity.ok(Map.of(
                "success", true,
                "page", birdPhotoService.adminList(q, status, page, size),
                "stats", birdPhotoService.stats()));
    }

    @PostMapping("/photos/{id}/approve")
    public ResponseEntity<?> approvePhoto(@PathVariable Long id) {
        birdPhotoService.review(id, "APPROVED");
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "照片已通过审核并加入公开图集"));
    }

    @PostMapping("/photos/{id}/reject")
    public ResponseEntity<?> rejectPhoto(@PathVariable Long id) {
        birdPhotoService.review(id, "REJECTED");
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "照片已驳回"));
    }

    @PostMapping("/photos/{id}/cover")
    public ResponseEntity<?> setPhotoCover(@PathVariable Long id) {
        birdPhotoService.setCover(id);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "已设为物种封面"));
    }

    @PutMapping("/photos/{id}")
    public ResponseEntity<?> updatePhoto(
            @PathVariable Long id,
            @RequestBody Map<String, String> body) {
        BirdPhotoItem photo = birdPhotoService.updateMetaAsManager(
                id,
                body == null ? null : body.get("caption"),
                body == null ? null : body.get("photographer"));
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "照片信息已更新",
                "photo", photo));
    }

    @DeleteMapping("/photos/{id}")
    public ResponseEntity<?> deletePhoto(@PathVariable Long id) {
        boolean deleted = birdPhotoService.delete(id, null, true);
        return ResponseEntity.ok(Map.of(
                "success", deleted,
                "message", deleted ? "照片已删除" : "照片不存在"));
    }
}
