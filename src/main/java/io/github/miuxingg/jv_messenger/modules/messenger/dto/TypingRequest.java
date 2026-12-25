package io.github.miuxingg.jv_messenger.modules.messenger.dto;

import java.util.UUID;

public record TypingRequest(UUID conversationId, boolean typing) {
}
