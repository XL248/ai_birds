package com.eco.bird.ai;

import java.util.List;

public record AiClassRecord(
        Integer classIndex,
        String className,
        String scientificName,
        String commonName,
        String englishName,
        String orderName,
        String familyName,
        List<String> aliases) {
}
