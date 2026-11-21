package com.eco.bird.birdcatalog;

public record BirdFacet(
        String key,
        String label,
        String parentKey,
        long count) {
}
