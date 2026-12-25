package io.github.miuxingg.jv_messenger.modules.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import io.github.miuxingg.jv_messenger.modules.auth.dto.RefreshTokenRepository;
import io.github.miuxingg.jv_messenger.modules.auth.dto.RefreshTokenRequest;
import io.github.miuxingg.jv_messenger.modules.auth.dto.RegisterRequest;
import io.github.miuxingg.jv_messenger.shared.exception.AppException;
import io.github.miuxingg.jv_messenger.shared.exception.ErrorCode;

@SpringBootTest
@Transactional // rollback sau mỗi test
class AuthServiceTests {
    @Autowired
    AuthService authService;
    @Autowired
    JwtService jwtService;
    @Autowired
    RefreshTokenRepository refreshTokenRepository;

    TokenResponse first;
    String userId;

    @BeforeEach
    void register() {
        String username = UUID.randomUUID().toString().substring(0, 20);
        first = authService.register(new RegisterRequest(username, "Abcdef1!", "Duke Test", null));
        userId = jwtService.validate(first.accessToken()).getSubject();
    }

    @Test
    void refreshIssuesANewPairForTheSameUser() {
        TokenResponse second = refresh(first);

        assertThat(second.refreshToken()).isNotEqualTo(first.refreshToken());
        assertThat(jwtService.validate(second.accessToken()).getSubject()).isEqualTo(userId);
        assertThat(refresh(second)).isNotNull();
    }

    @Test
    void oldTokenWorksOnlyDuringTheGracePeriod() {
        refresh(first);
        RefreshTokenEntity old = myTokens().stream()
                .min((a, b) -> a.getExpiredAt().compareTo(b.getExpiredAt())).orElseThrow();
        Instant limit = old.getExpiredAt();
        assertThat(limit).isBefore(Instant.now().plusSeconds(31));

        refresh(first); // dùng lại trong 30 giây: vẫn được, nhưng không được gia hạn thêm
        assertThat(old.getExpiredAt()).isEqualTo(limit);

        old.expireBy(Instant.now().minusSeconds(1));
        assertRejected(first.refreshToken());
    }

    @Test
    void unknownAndRevokedTokensAreRejected() {
        assertRejected("khong-ton-tai");
        myTokens().forEach(RefreshTokenEntity::revoke);
        assertRejected(first.refreshToken());
    }

    @Test
    void cleanerDeletesOnlyExpiredTokens() {
        refresh(first);
        myTokens().stream().min((a, b) -> a.getExpiredAt().compareTo(b.getExpiredAt())).orElseThrow()
                .expireBy(Instant.now().minusSeconds(1));

        refreshTokenRepository.deleteExpired(Instant.now());

        assertThat(myTokens()).hasSize(1);
    }

    private TokenResponse refresh(TokenResponse tokens) {
        return authService.refresh(new RefreshTokenRequest(tokens.refreshToken()));
    }

    private void assertRejected(String refreshToken) {
        assertThatThrownBy(() -> authService.refresh(new RefreshTokenRequest(refreshToken)))
                .isInstanceOfSatisfying(AppException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_REFRESH_TOKEN));
    }

    private List<RefreshTokenEntity> myTokens() {
        return refreshTokenRepository.findAll().stream()
                .filter(t -> t.getUser().getId().toString().equals(userId))
                .toList();
    }
}
