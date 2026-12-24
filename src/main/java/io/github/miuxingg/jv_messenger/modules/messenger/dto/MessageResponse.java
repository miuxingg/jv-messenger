package io.github.miuxingg.jv_messenger.modules.messenger.dto;

import io.github.miuxingg.jv_messenger.modules.messenger.constants.MessageType;
import io.github.miuxingg.jv_messenger.modules.messenger.entities.MessageEntity;
import io.github.miuxingg.jv_messenger.modules.users.dto.UserResponse;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;


public record MessageResponse(
        UUID id, UUID conversationId, long seq, UUID clientMessageId, MessageType type,
        UserResponse sender, String content, Map<String, Object> metadata, UUID replyToId,
        Instant createdAt, Instant editedAt, Instant deletedAt) {

    public static MessageResponse from(MessageEntity m) {
        return new MessageResponse(
                m.getId(),
                m.getConversation().getId(),
                m.getSeq(),
                m.getClientMessageId(),
                m.getType(),
                UserResponse.from(m.getSender()),
                m.getDeletedAt() == null ? m.getContent() : null,
                m.getMetadata(),
                m.getReplyTo() == null ? null : m.getReplyTo().getId(),
                m.getCreatedAt(),
                m.getEditedAt(),
                m.getDeletedAt());
    }
}