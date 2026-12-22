package io.github.miuxingg.jv_messenger.modules.auth.dto;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import io.github.miuxingg.jv_messenger.modules.auth.RefreshTokenEntity;

public interface RefreshTokenRepository extends JpaRepository<RefreshTokenEntity, UUID> {
    Optional<RefreshTokenEntity> findByTokenHash(String token);
    void deleteByUserId(UUID userId);
}
