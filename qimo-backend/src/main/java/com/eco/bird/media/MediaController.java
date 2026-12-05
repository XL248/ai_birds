package com.eco.bird.media;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequestMapping("/api/media")
@RequiredArgsConstructor
public class MediaController {
    private final MediaStorageService mediaStorageService;

    @PostMapping("/observation")
    @PreAuthorize("hasAuthority('social.checkin')")
    public ResponseEntity<Map<String, Object>> uploadObservationImage(
            @RequestParam("file") MultipartFile file) {
        String url = mediaStorageService.store("observations", file);
        return ResponseEntity.ok(Map.of("success", true, "url", url));
    }
}
