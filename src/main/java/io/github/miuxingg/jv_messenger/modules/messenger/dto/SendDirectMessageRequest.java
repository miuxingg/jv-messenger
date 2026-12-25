package io.github.miuxingg.jv_messenger.modules.messenger.dto;

import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Phải có content hoặc attachmentIds, kiểm tra trong MessageService. */
public record SendDirectMessageRequest(
                @NotNull UUID recipientId,
                @NotNull UUID clientMessageId,
                @Size(max = 5000) @Pattern(regexp = "[^\\x00]*") String content,
                @Size(max = 10) List<@NotNull UUID> attachmentIds) {
}