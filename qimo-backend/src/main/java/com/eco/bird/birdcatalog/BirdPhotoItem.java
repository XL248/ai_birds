package com.eco.bird.birdcatalog;

public record BirdPhotoItem(
        Long id,
        Integer speciesId,
        String speciesName,
        String speciesSlug,
        String imageUrl,
        String thumbnailUrl,
        String caption,
        String photographer,
        String sourceType,
        String reviewStatus,
        String observedAt,
        String location,
        boolean cover,
        String createdAt,
        Integer uploadedBy) {
}
