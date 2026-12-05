package com.eco.bird.ai;

public record AiFeedbackRequest(
        String requestId,
        String result,
        String selectedScientificName,
        Integer selectedSpeciesId) {
}
