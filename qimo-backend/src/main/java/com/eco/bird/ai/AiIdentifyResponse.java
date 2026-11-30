package com.eco.bird.ai;

import java.util.List;

public record AiIdentifyResponse(
        String requestId,
        String status,
        String message,
        String modelVersion,
        double threshold,
        int latencyMs,
        boolean multi,
        List<AiBirdCandidate> candidates,
        List<AiFamilyCandidate> familyCandidates,
        List<String> knowledgeFacts,
        List<String> referenceImages) {
}
