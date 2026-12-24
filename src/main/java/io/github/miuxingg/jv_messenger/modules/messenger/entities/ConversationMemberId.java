package io.github.miuxingg.jv_messenger.modules.messenger.entities;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Embeddable;

@Embeddable
public class ConversationMemberId implements Serializable {
    private UUID userId;
    private UUID conversationId;

    protected ConversationMemberId(){}

    public ConversationMemberId(UUID userId, UUID conversationId){
        this.userId = userId;
        this.conversationId = conversationId;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof ConversationMemberId other
                && Objects.equals(conversationId, other.conversationId)
                && Objects.equals(userId, other.userId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(userId, conversationId);
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getConversationId() {
        return conversationId;
    }
}