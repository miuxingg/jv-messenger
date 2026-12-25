package io.github.miuxingg.jv_messenger.modules.attachments;

import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UuidGenerator;

import io.github.miuxingg.jv_messenger.modules.messenger.entities.MessageEntity;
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
import lombok.Getter;

@Entity
@Getter
@Table(name = "attachments", uniqueConstraints = {
        @UniqueConstraint(name = "uk_attachments_storage_key", columnNames = "storage_key")
})
public class AttachmentEntity {
    private static final String FILES_PREFIX = "files/";

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "uploader_id", nullable = false, updatable = false)
    private UserEntity uploader;

    // null: chưa gửi, hoặc tin nhắn đã bị xóa
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "message_id")
    private MessageEntity message;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AttachmentStatus status;

    @Column(nullable = false, updatable = false)
    private String storageKey;

    @Column
    private String thumbnailKey;

    @Column(nullable = false, updatable = false)
    private String fileName;

    @Column(nullable = false, length = 100)
    private String mimeType;

    @Column(nullable = false)
    private long sizeBytes;

    @Column
    private Integer width;

    @Column
    private Integer height;

    // Thứ tự trong tin nhắn
    @Column(nullable = false)
    private int position;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected AttachmentEntity() {
    }

    public AttachmentEntity(UserEntity uploader, String fileName, String mimeType, long sizeBytes) {
        this.uploader = uploader;
        this.fileName = fileName;
        this.mimeType = mimeType;
        this.sizeBytes = sizeBytes;
        this.status = AttachmentStatus.PENDING;
        this.storageKey = FILES_PREFIX + UUID.randomUUID();
    }

    // Client chỉ được ghi vào tmp/. File đã kiểm tra mới được chuyển sang files/
    public String uploadKey() {
        return "tmp/" + storageKey.substring(FILES_PREFIX.length());
    }

    public String newThumbnailKey() {
        return "thumbnails/" + storageKey.substring(FILES_PREFIX.length());
    }

    public AttachmentType getType() {
        return ImageFormat.isImage(mimeType) ? AttachmentType.IMAGE : AttachmentType.FILE;
    }

    public void attachTo(MessageEntity message, int position) {
        this.message = message;
        this.position = position;
    }
}
