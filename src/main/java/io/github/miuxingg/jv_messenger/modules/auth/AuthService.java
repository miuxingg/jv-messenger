package io.github.miuxingg.jv_messenger.modules.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.github.miuxingg.jv_messenger.config.JwtProperties;
import io.github.miuxingg.jv_messenger.modules.auth.dto.RegisterRequest;
import io.github.miuxingg.jv_messenger.modules.users.UserEntity;
import io.github.miuxingg.jv_messenger.modules.users.UserRepository;

@Service
public class AuthService {
    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final JwtProperties jwtProperties;

    public  AuthService(
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            JwtProperties jwtProperties) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.jwtProperties = jwtProperties;
    }

    @Transactional
    public TokenResponse register(RegisterRequest req){
        if(userRepository.existsByUsername(req.username().toLowerCase().trim())){
            throw new IllegalArgumentException("Email already exists");
        }
        UserEntity user = userRepository.save(new UserEntity(req.username().toLowerCase().trim(), passwordEncoder.encode(req.password()), "user"));
        return issueTokens(user);
    }

    private TokenResponse issueTokens(UserEntity user){
        String token = jwtService.generateAccessToken(user.getId());
        String rawRefreshToken = UUID.randomUUID() + "." + UUID.randomUUID();
        RefreshTokenEntity entity = new RefreshTokenEntity(user, sha256(rawRefreshToken), Instant.now().plus(jwtProperties.refreshTokenTtl()));
        refreshTokenRepository.save(entity);
        return TokenResponse.bearer(token, rawRefreshToken);
    }

    private String sha256(String value){
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
