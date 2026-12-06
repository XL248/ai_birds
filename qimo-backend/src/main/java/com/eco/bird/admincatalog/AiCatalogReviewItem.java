package com.eco.bird.admincatalog;

public record AiCatalogReviewItem(
        Integer id,
        Integer classIndex,
        String commonName,
        String scientificName,
        String englishName,
        String orderName,
        String familyName,
        boolean matched,
        Integer matchedSpeciesId,
        String reviewStatus,
        String syncedAt) {
}
