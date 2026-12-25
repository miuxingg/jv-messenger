package io.github.miuxingg.jv_messenger.modules.messenger.dto;

import java.util.UUID;

public record TypingResponse(UUID conversationId, UUID userId, boolean typing) {
}
