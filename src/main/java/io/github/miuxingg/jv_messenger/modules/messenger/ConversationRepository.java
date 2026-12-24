package io.github.miuxingg.jv_messenger.modules.messenger;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import io.github.miuxingg.jv_messenger.modules.messenger.entities.ConversationEntity;
import jakarta.persistence.LockModeType;

public interface ConversationRepository extends JpaRepository<ConversationEntity, UUID> {
    
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c from ConversationEntity c where c.id = :id ")
    Optional<ConversationEntity> findByIdForUpdate(UUID id);

    @Modifying
    @Query(value = """
            INSERT INTO conversations (id, type, direct_key, created_by_id, last_seq, created_at, updated_at)
            VALUES (:id, 'DIRECT', :directKey, :createdBy, 0, now(), now())
            ON CONFLICT (direct_key) DO NOTHING
            """, nativeQuery = true)
    int insertDirectIfAbsent(UUID id, String directKey, UUID createdBy);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from ConversationEntity c where c.directKey = :directKey")
    Optional<ConversationEntity> findByDirectKeyForUpdate(String directKey);
}
