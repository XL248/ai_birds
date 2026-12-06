package com.eco.bird.admincatalog;

import java.util.List;

public record AiCatalogReviewPage(
        List<AiCatalogReviewItem> items,
        long total,
        int page,
        int size,
        int totalPages) {
}
