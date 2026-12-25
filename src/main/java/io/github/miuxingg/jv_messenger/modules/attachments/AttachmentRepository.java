package io.github.miuxingg.jv_messenger.modules.attachments;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.LockModeType;

public interface AttachmentRepository extends JpaRepository<AttachmentEntity, UUID> {
    Optional<AttachmentEntity> findByIdAndUploaderId(UUID id, UUID uploaderId);

    @Query("""
            select a from AttachmentEntity a
            left join fetch a.message m
            where a.id = :id and a.status = AttachmentStatus.READY
            """)
    Optional<AttachmentEntity> findReadyWithMessage(UUID id);

    @Query("""
            select a from AttachmentEntity a
            where a.message.id in :messageIds
            order by a.message.id, a.position
            """)
    List<AttachmentEntity> findByMessageIds(Collection<UUID> messageIds);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from AttachmentEntity a where a.id in :ids order by a.id")
    List<AttachmentEntity> findAllForUpdate(Collection<UUID> ids);

    // Chỉ một request chuyển được trạng thái, nên file không bị xử lý hai lần cùng lúc
    @Transactional
    @Modifying(clearAutomatically = true)
    @Query("update AttachmentEntity a set a.status = :to where a.id = :id and a.status = :from")
    int changeStatus(UUID id, AttachmentStatus from, AttachmentStatus to);

    @Transactional
    @Modifying(clearAutomatically = true)
    @Query("""
            update AttachmentEntity a
            set a.status = AttachmentStatus.READY, a.mimeType = :mimeType, a.sizeBytes = :sizeBytes,
                a.width = :width, a.height = :height, a.thumbnailKey = :thumbnailKey
            where a.id = :id and a.status = AttachmentStatus.PROCESSING
            """)
    int markReady(UUID id, String mimeType, long sizeBytes, Integer width, Integer height, String thumbnailKey);

    @Modifying
    @Query("update AttachmentEntity a set a.message = null where a.message.id = :messageId")
    int detachFromMessage(UUID messageId);

    // SKIP LOCKED: bỏ qua file đang được gửi, và nhiều instance không dọn trùng nhau
    @Query(value = """
            SELECT * FROM attachments
            WHERE message_id IS NULL AND created_at < :createdBefore
            ORDER BY created_at
            LIMIT :limit
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<AttachmentEntity> findUnusedForUpdate(Instant createdBefore, int limit);
}
