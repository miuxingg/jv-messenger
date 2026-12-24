package io.github.miuxingg.jv_messenger.modules.messenger.dto;

import java.time.Instant;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record FindConversationRequest(
        Instant before,
        @Min(1) @Max(50) Integer limit) {

    private static final Instant FAR_FUTURE = Instant.parse("9999-12-31T00:00:00Z");

    public FindConversationRequest {
        if (before == null) before = FAR_FUTURE;
        if (limit == null) limit = 20;
    }
}