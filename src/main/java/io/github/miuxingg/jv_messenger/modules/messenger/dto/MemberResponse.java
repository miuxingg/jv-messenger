package io.github.miuxingg.jv_messenger.modules.messenger.dto;

import java.time.Instant;
import java.util.UUID;

import io.github.miuxingg.jv_messenger.modules.messenger.constants.MemberRole;
import io.github.miuxingg.jv_messenger.modules.messenger.entities.ConversationMemberEntity;

public record MemberResponse(UUID userId, String name, String avatar, MemberRole role, Instant joinedAt,
        long lastReadSeq) {

    public static MemberResponse from(ConversationMemberEntity m) {
        return new MemberResponse(m.getId().getUserId(), m.getUser().getName(), m.getUser().getAvatar(),
                m.getRole(), m.getJoinedAt(), m.getLastReadSeq());
    }
}