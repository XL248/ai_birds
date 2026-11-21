package com.eco.bird.admincatalog;

import com.eco.bird.ai.BirdAiService;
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

    @GetMapping("/species")
    public ResponseEntity<?> species(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "false") boolean missingImage) {
        return ResponseEntity.ok(Map.of(
                "success", true,
                "items", catalogService.list(q, missingImage),
                "modelAvailable", !birdAiService.modelScientificNames().isEmpty()));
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
}
