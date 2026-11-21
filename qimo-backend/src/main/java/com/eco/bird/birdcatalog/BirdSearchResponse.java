package com.eco.bird.birdcatalog;

import java.util.List;
import java.util.Map;

public record BirdSearchResponse(
        List<BirdItem> items,
        long total,
        int page,
        int size,
        int totalPages,
        Map<String, List<BirdFacet>> facets) {
}
