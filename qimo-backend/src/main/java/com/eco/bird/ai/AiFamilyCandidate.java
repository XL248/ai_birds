package com.eco.bird.ai;

public record AiFamilyCandidate(
        String family,
        double confidence,
        String bestSpecies,
        double bestProbability) {
}
