package io.github.miuxingg.jv_messenger.modules.users.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Trường không gửi (hoặc null) thì giữ nguyên. */
public record UpdateMeRequest(
    @Size(min = 5, max = 25)
    @Pattern(regexp = "[^\\x00]*[^\\s\\x00][^\\x00]*", message = "must not be blank")
    String name,

    // Mã màu (#RGB, #RRGGBB) hoặc link ảnh http(s)
    @Size(max = 500)
    @Pattern(regexp = AVATAR_PATTERN, message = AVATAR_MESSAGE)
    String avatar
) {
    // Dùng chung với RegisterRequest
    public static final String AVATAR_PATTERN = "#([0-9A-Fa-f]{3}|[0-9A-Fa-f]{6})|https?://[^\\s\\x00-\\x1F]+";
    public static final String AVATAR_MESSAGE = "must be a hex color or an http(s) URL";
}
