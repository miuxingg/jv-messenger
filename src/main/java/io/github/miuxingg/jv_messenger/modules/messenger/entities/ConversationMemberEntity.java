package io.github.miuxingg.jv_messenger.modules.messenger.entities;

import java.time.Instant;

import org.hibernate.annotations.CreationTimestamp;

import io.github.miuxingg.jv_messenger.modules.messenger.constants.MemberRole;
import io.github.miuxingg.jv_messenger.modules.users.UserEntity;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;

@Entity
@Table(name = "conversation_members")
public class ConversationMemberEntity {
    @EmbeddedId
    private ConversationMemberId id;

    @MapsId("userId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(nullable = false)
    private UserEntity user;

    @MapsId("conversationId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(nullable = false)
    private ConversationEntity conversation;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private MemberRole role;

    @Column(nullable = false)
    private Instant joinedAt;

    @Column(nullable = true)
    private Instant leftAt;

    @Column(nullable = false)
    private long lastReadSeq;

    protected ConversationMemberEntity() {
    }

    public ConversationMemberEntity(UserEntity user, ConversationEntity conversation, MemberRole role) {
        this.id = new ConversationMemberId(user.getId(), conversation.getId());
        this.user = user;
        this.conversation = conversation;
        this.role = role;
        this.lastReadSeq = conversation.getLastSeq();
        this.joinedAt = Instant.now();
    }

    public boolean leave() {
        Instant now = Instant.now();
        this.leftAt = now;
        return true;
    }

    public boolean rejoin() {
        Instant now = Instant.now();
        this.leftAt = null;
        this.joinedAt = now;
        this.role = MemberRole.MEMBER;
        this.lastReadSeq = conversation.getLastSeq();
        return true;
    }

    public void promoteToOwner() {
        this.role = MemberRole.OWNER;
    }

    public void markRead(long seq) {
        this.lastReadSeq = Math.max(lastReadSeq, Math.min(seq, conversation.getLastSeq()));
    }

    public ConversationEntity getConversation() {
        return conversation;
    }

    public ConversationMemberId getId() {
        return id;
    }

    public Instant getJoinedAt() {
        return joinedAt;
    }

    public Instant getLeftAt() {
        return leftAt;
    }

    public MemberRole getRole() {
        return role;
    }

    public UserEntity getUser() {
        return user;
    }

    public long getLastReadSeq() {
        return lastReadSeq;
    }
}
