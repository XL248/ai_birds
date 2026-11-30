package com.eco.bird.admincatalog;

import com.eco.bird.ai.BirdAiService;
import com.eco.bird.ai.AiCatalogService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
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
}
