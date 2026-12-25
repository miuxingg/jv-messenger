package io.github.miuxingg.jv_messenger.modules.auth;

import java.time.Instant;

import io.github.miuxingg.jv_messenger.modules.users.UserEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "refresh_token")
public class RefreshTokenEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(nullable = false)
    private UserEntity user;

    @Column(nullable = false, unique = true)
    private String tokenHash;

    @Column(nullable = true)
    private Instant expiredAt;

    @Column(nullable = false)
    private boolean revoked = false;

    protected RefreshTokenEntity() {
    }

    public RefreshTokenEntity(UserEntity userEntity, String tokenHash, Instant expiredAt) {
        this.user = userEntity;
        this.tokenHash = tokenHash;
        this.expiredAt = expiredAt;
    }

    public Instant getExpiredAt() {
        return expiredAt;
    }

    public String getId() {
        return id;
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public UserEntity getUser() {
        return user;
    }

    public boolean isUsable(Instant now) {
        return !revoked && expiredAt != null && now.isBefore(expiredAt);
    }

    public void expireBy(Instant limit) {
        if (expiredAt == null || limit.isBefore(expiredAt)) {
            this.expiredAt = limit;
        }
    }

    public void revoke() {
        this.revoked = true;
    }
}
