package com.eco.bird.ai;

public record AiChatRequest(
        String question,
        String commonName,
        String scientificName) {
}
