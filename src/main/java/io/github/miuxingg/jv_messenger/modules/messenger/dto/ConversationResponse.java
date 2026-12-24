package io.github.miuxingg.jv_messenger.modules.messenger.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import io.github.miuxingg.jv_messenger.modules.messenger.constants.ConversationType;
import io.github.miuxingg.jv_messenger.modules.users.dto.UserResponse;

public record ConversationResponse(
        UUID id,
        ConversationType type,
        String name,
        List<UserResponse> otherMembers,
        int memberCount,
        UserResponse otherUser, 
        MessageResponse lastMessage,
        long lastReadSeq,
        long unreadCount,
        Instant lastActivityAt) {}