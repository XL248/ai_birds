package com.eco.bird.ai;

import com.eco.bird.birdcatalog.BirdItem;

public record AiBirdCandidate(
        boolean matched,
        Integer speciesId,
        String slug,
        String commonName,
        String scientificName,
        String englishName,
        String orderName,
        String familyName,
        double confidence,
        String region,
        BirdItem bird) {
}
