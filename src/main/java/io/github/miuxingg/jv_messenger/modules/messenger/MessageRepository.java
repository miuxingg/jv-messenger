package io.github.miuxingg.jv_messenger.modules.messenger;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import io.github.miuxingg.jv_messenger.modules.messenger.entities.MessageEntity;
import jakarta.persistence.LockModeType;

public interface MessageRepository extends JpaRepository<MessageEntity, UUID> {
    Optional<MessageEntity> findBySenderIdAndClientMessageId(UUID senderId, UUID clientMessageId);

    Optional<MessageEntity> findByIdAndConversationIdAndDeletedAtIsNull(UUID id, UUID conversationId);

    @Query("""
            select m from MessageEntity m
            join fetch m.sender
            where m.conversation.id = :conversationId and m.seq < :beforeSeq
            order by m.seq desc
            """)
    List<MessageEntity> findBefore(UUID conversationId, long beforeSeq, Limit limit);

    @Query("""
            select m from MessageEntity m
            join fetch m.sender
            where m.conversation.id = :conversationId and m.seq > :afterSeq
            order by m.seq asc
            """)
    List<MessageEntity> findAfter(UUID conversationId, long afterSeq, Limit limit);

    @Query("""
            select m from MessageEntity m
            join fetch m.sender
            join m.conversation c
            where c.id in :conversationIds and m.seq = c.lastSeq
            """)
    List<MessageEntity> findLastMessages(Collection<UUID> conversationIds);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from MessageEntity m where m.id = :id and m.conversation.id = :conversationId")
    Optional<MessageEntity> findForUpdate(UUID id, UUID conversationId);

    @Query(value = """
            SELECT m.id FROM messages m
            WHERE m.conversation_id = :conversationId
              AND m.content_tsv @@ websearch_to_tsquery('simple', public.immutable_unaccent(:keyword))
              AND m.deleted_at IS NULL AND m.type = 'TEXT'
              AND m.seq < :beforeSeq
            ORDER BY m.seq DESC
            LIMIT :limit
            """, nativeQuery = true)
    List<UUID> searchIds(UUID conversationId, String keyword, long beforeSeq, int limit);

    @Query("""
            select m from MessageEntity m
            join fetch m.sender
            where m.id in :ids
            order by m.seq desc
            """)
    List<MessageEntity> findAllWithSender(Collection<UUID> ids);

}
