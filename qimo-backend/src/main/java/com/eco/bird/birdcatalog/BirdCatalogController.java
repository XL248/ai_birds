package com.eco.bird.birdcatalog;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/birds")
@RequiredArgsConstructor
public class BirdCatalogController {
    private final BirdCatalogService birdCatalogService;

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
        return ResponseEntity.ok(Map.of("success", true, "bird", item));
    }
}
