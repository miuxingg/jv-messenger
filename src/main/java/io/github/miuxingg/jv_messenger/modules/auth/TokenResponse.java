package io.github.miuxingg.jv_messenger.modules.auth;

public record TokenResponse(String accessToken, String refreshToken, String tokenType) {
    public static TokenResponse bearer(String access, String refresh){
        return new TokenResponse(access, refresh, "Bearer");
    }
}
