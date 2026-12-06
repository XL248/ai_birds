package com.eco.bird.media;

public record StoredImage(
        String imageUrl,
        String thumbnailUrl,
        int width,
        int height,
        long fileSize) {
}
