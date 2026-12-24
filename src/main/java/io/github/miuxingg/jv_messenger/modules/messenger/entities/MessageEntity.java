package io.github.miuxingg.jv_messenger.modules.messenger.entities;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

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
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "messages", uniqueConstraints = {
    @UniqueConstraint(name = "uk_messages_conversation_seq", columnNames = {"conversation_id", "seq"}),
    @UniqueConstraint(name = "uk_messages_sender_client", columnNames = {"sender_id", "client_message_id"})
})
public class MessageEntity {
    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "conversation_id", nullable = false, updatable = false)
    private ConversationEntity conversation;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sender_id", nullable = false, updatable = false)
    private UserEntity sender;

    // null là message do hệ thống tạo (vd: A đã join nhóm)
    @Column(nullable = true)
    private UUID clientMessageId;

    @Column(columnDefinition = "text")
    private String content;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 30)
    private MessageType type;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private Map<String, Object> metadata;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reply_to_id", updatable = false)
    private MessageEntity replyTo;

    @Column(nullable = false, updatable = false)
    private long seq;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column()
    private Instant editedAt;

    @Column()
    private Instant deletedAt;

    protected MessageEntity(){}

    private MessageEntity(ConversationEntity conversation, UserEntity sender, long seq, MessageType messageType){
        this.conversation = conversation;
        this.sender = sender;
        this.type = messageType;
        this.seq = seq;
    }

    public static MessageEntity text(ConversationEntity conversation, UserEntity sender, long seq, UUID messageId, String content, MessageEntity replyTo){
        MessageEntity message = new MessageEntity(conversation, sender, seq, MessageType.TEXT);
        message.clientMessageId = messageId;
        message.content = content;
        message.replyTo = replyTo;
        return message;
    }

    public static MessageEntity system(ConversationEntity conversation, UserEntity actor, long seq, MessageType type, Map<String, Object> metadata) {
        MessageEntity message = new MessageEntity(conversation, actor, seq, type);
        message.metadata = metadata;
        return message;
    }

    public void edit(String content, Instant now) {
        this.content = content;
        this.editedAt = now;
    }

    public void delete(Instant now) { this.deletedAt = now; }

    public UUID getId() {
        return id;
    }
    public UUID getClientMessageId() {
        return clientMessageId;
    }
    public String getContent() {
        return content;
    }
    public ConversationEntity getConversation() {
        return conversation;
    }
    public Instant getCreatedAt() {
        return createdAt;
    }
    public Instant getDeletedAt() {
        return deletedAt;
    }
    public Instant getEditedAt() {
        return editedAt;
    }
    public Map<String, Object> getMetadata() {
        return metadata;
    }
    public MessageEntity getReplyTo() {
        return replyTo;
    }
    public UserEntity getSender() {
        return sender;
    }
    public MessageType getType() {
        return type;
    }
    public long getSeq() {
        return seq;
    }

}
