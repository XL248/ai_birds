package com.eco.bird.ai;

import java.util.List;

public record AiChatResponse(
        String reply,
        List<AiChatBird> birds,
        String mode,
        int latencyMs) {
}
