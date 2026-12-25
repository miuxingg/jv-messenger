package io.github.miuxingg.jv_messenger.modules.auth;

import java.time.Instant;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import io.github.miuxingg.jv_messenger.modules.auth.dto.RefreshTokenRepository;
import lombok.RequiredArgsConstructor;

/** Mỗi lần gia hạn phiên để lại một token cũ, nên cần dọn các token đã hết hạn. */
@Component
@RequiredArgsConstructor
public class RefreshTokenCleaner {
    private final RefreshTokenRepository refreshTokenRepository;

    @Scheduled(initialDelayString = "PT5M", fixedDelayString = "PT1H")
    @Transactional
    public void deleteExpired() {
        refreshTokenRepository.deleteExpired(Instant.now());
    }
}
