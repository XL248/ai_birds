package com.eco.bird.admincatalog;

public record AdminBirdCatalogItem(
        Integer id,
        String commonName,
        String scientificName,
        String orderName,
        String familyName,
        String imageUrl,
        boolean representative,
        boolean aiMapped,
        String updatedAt) {
}
