package io.github.miuxingg.jv_messenger.modules.messenger.entities;

import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;

import io.github.miuxingg.jv_messenger.modules.messenger.constants.ConversationType;
import io.github.miuxingg.jv_messenger.modules.messenger.constants.MessageType;
import io.github.miuxingg.jv_messenger.modules.users.UserEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "conversations")
public class ConversationEntity {
    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;
    
    @Column(nullable = true, length = 50)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 30)
    private ConversationType type;

    @Column(nullable = true, updatable = false, unique = true)
    private String directKey;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by_id", nullable = true, updatable = false)
    private UserEntity createdBy;

    @Column(nullable = false)
    private long lastSeq = 0;

    private Instant lastMessageAt;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private Instant updatedAt;

    protected ConversationEntity(){}

    public static ConversationEntity group(String name, UserEntity createdBy) {
        ConversationEntity conversation = new ConversationEntity();
        conversation.type = ConversationType.GROUP;
        conversation.createdBy = createdBy;
        conversation.rename(name);
        return conversation;
    }

    public static String directKey(UUID userA, UUID userB) {
        String a = userA.toString();
        String b = userB.toString();
        return a.compareTo(b) < 0 ? a + ":" + b : b + ":" + a;
    }

    public void rename(String name) {
        this.name = (name == null || name.isBlank()) ? null : name.strip();
    }

    public long nextSeq(Instant now) {
        this.lastMessageAt = now;
        return ++this.lastSeq;
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDirectKey() {
        return directKey;
    }

    public UserEntity getCreatedBy() {
        return createdBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public ConversationType getType() {
        return type;
    }

    public Instant getLastMessageAt() {
        return lastMessageAt;
    }

    public long getLastSeq() {
        return lastSeq;
    }
}
