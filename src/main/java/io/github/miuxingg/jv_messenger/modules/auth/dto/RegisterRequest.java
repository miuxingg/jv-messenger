package io.github.miuxingg.jv_messenger.modules.auth.dto;

import io.github.miuxingg.jv_messenger.modules.users.dto.UpdateMeRequest;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
    @NotBlank
    @Size(min = 5, max = 25)
    String username,

    @NotBlank
    @Size(min = 8, max = 20)
    @Pattern(regexp = PASSWORD_PATTERN, message = PASSWORD_MESSAGE)
    String password,

    @NotBlank
    @Size(min = 5, max = 25)
    String name,

    // Không bắt buộc: mã màu hoặc link ảnh
    @Size(max = 500)
    @Pattern(regexp = UpdateMeRequest.AVATAR_PATTERN, message = UpdateMeRequest.AVATAR_MESSAGE)
    String avatar
) {
    // Dùng chung với LoginRequest. Ký tự đặc biệt là các dấu ASCII như ! @ # $ % _ -. Client dùng cùng quy tắc (features/auth/schemas.ts)
    public static final String PASSWORD_PATTERN =
            "(?=.*[a-z])(?=.*[A-Z])(?=.*[0-9])(?=.*[!-/:-@\\[-`{-~]).*";
    public static final String PASSWORD_MESSAGE =
            "must contain a lowercase letter, an uppercase letter, a digit and a special character";
}
