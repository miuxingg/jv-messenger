package io.github.miuxingg.jv_messenger.modules.messenger.dto;

import java.util.UUID;

/** Dữ liệu của event conversation:read: userId đã đọc đến tin có seq = lastReadSeq. */
public record ConversationReadResponse(UUID conversationId, UUID userId, long lastReadSeq) {
}
