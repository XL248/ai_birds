package com.eco.bird.birdcatalog;

import java.util.List;

public record BirdItem(
        Integer id,
        String slug,
        String commonName,
        String scientificName,
        String englishName,
        String genusName,
        String orderName,
        String familyName,
        String description,
        String imageUrl,
        String commonLevel,
        String residency,
        String protectionLevel,
        boolean representative,
        List<String> habitats,
        int photoCount,
        List<BirdPhotoItem> previewPhotos) {
}
