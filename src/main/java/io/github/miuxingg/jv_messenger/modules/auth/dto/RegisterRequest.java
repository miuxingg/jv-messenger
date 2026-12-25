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
    @Size(min = 5, max = 50)
    String password,

    @NotBlank
    @Size(min = 5, max = 25)
    String name,

    // Không bắt buộc: mã màu hoặc link ảnh
    @Size(max = 500)
    @Pattern(regexp = UpdateMeRequest.AVATAR_PATTERN, message = UpdateMeRequest.AVATAR_MESSAGE)
    String avatar
){}
