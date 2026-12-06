package com.eco.bird.admincatalog;

public record AiCatalogReviewResult(
        Integer speciesId,
        String slug,
        String reviewStatus,
        String message) {
}
