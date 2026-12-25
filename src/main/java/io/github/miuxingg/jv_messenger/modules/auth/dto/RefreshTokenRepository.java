package io.github.miuxingg.jv_messenger.modules.auth.dto;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import io.github.miuxingg.jv_messenger.modules.auth.RefreshTokenEntity;

public interface RefreshTokenRepository extends JpaRepository<RefreshTokenEntity, UUID> {
    Optional<RefreshTokenEntity> findByTokenHash(String token);
    void deleteByUserId(UUID userId);

    @Modifying
    @Query("delete from RefreshTokenEntity t where t.expiredAt < :now")
    int deleteExpired(Instant now);
}
