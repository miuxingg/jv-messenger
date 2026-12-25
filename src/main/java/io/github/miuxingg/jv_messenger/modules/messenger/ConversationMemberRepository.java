package io.github.miuxingg.jv_messenger.modules.messenger;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import io.github.miuxingg.jv_messenger.modules.messenger.entities.ConversationMemberEntity;
import io.github.miuxingg.jv_messenger.modules.messenger.entities.ConversationMemberId;

public interface ConversationMemberRepository extends JpaRepository<ConversationMemberEntity, ConversationMemberId> {
        Optional<ConversationMemberEntity> findByIdAndLeftAtIsNull(ConversationMemberId id);

        boolean existsByIdAndLeftAtIsNull(ConversationMemberId id);

        @Query("""
                        select m from ConversationMemberEntity m
                        join fetch m.conversation c
                        where m.id.userId = :userId and m.leftAt is null and c.directKey = :directKey
                        """)
        Optional<ConversationMemberEntity> findDirect(UUID userId, String directKey);

        @Query("""
                        select m from ConversationMemberEntity m
                        join fetch m.conversation c
                        where m.id.userId = :userId and m.leftAt is null
                        and coalesce(c.lastMessageAt, c.createdAt) < :before
                        order by coalesce(c.lastMessageAt, c.createdAt) desc, c.id desc
                        """)
        List<ConversationMemberEntity> findMine(UUID userId, Instant before, Limit limit);

        @Query("""
                        select m from ConversationMemberEntity m
                        join fetch m.user
                        where m.id.conversationId in :conversationIds and m.leftAt is null
                        order by m.joinedAt, m.id.userId
                        """)
        List<ConversationMemberEntity> findActiveMembers(Collection<UUID> conversationIds);

        // Những người đang ở chung ít nhất một hội thoại với userId, không gồm chính userId
        @Query("""
                        select distinct other.id.userId from ConversationMemberEntity mine
                        join ConversationMemberEntity other on other.id.conversationId = mine.id.conversationId
                        where mine.id.userId = :userId and mine.leftAt is null
                        and other.leftAt is null and other.id.userId <> :userId
                        """)
        List<UUID> findContactIds(UUID userId);

        // Trả về 0 khi vị trí đọc không tăng, hoặc không phải thành viên
        @Modifying
        @Query(value = """
                        UPDATE conversation_members m
                        SET last_read_seq = LEAST(:seq, c.last_seq)
                        FROM conversations c
                        WHERE c.id = m.conversation_id
                        AND m.conversation_id = :conversationId
                        AND m.user_id = :userId
                        AND m.left_at IS NULL
                        AND m.last_read_seq < LEAST(:seq, c.last_seq)
                        """, nativeQuery = true)
        int markRead(UUID userId, UUID conversationId, long seq);

        @Query("""
                        select m from ConversationMemberEntity m
                        join fetch m.conversation
                        where m.id = :id and m.leftAt is null
                        """)
        Optional<ConversationMemberEntity> findActiveWithConversation(ConversationMemberId id);

        // Gồm cả người đã rời nhóm
        @Query("""
                        select m from ConversationMemberEntity m
                        where m.id.conversationId = :conversationId and m.id.userId in :userIds
                        """)
        List<ConversationMemberEntity> findAllMembers(UUID conversationId, Collection<UUID> userIds);
}
