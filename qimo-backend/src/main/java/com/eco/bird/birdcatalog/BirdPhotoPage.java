package com.eco.bird.birdcatalog;

import java.util.List;

public record BirdPhotoPage(
        List<BirdPhotoItem> items,
        long total,
        int page,
        int size,
        boolean hasMore) {
}
