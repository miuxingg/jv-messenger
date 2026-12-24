package io.github.miuxingg.jv_messenger.modules.messenger.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record SendDirectMessageRequest(
                @NotNull UUID recipientId,
                @NotNull UUID clientMessageId,
                @NotBlank @Size(max = 5000) @Pattern(regexp = "[^\\x00]*") String content) {
}