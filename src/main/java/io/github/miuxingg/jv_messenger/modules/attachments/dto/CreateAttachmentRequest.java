package io.github.miuxingg.jv_messenger.modules.attachments.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CreateAttachmentRequest(
        @NotBlank @Size(max = 255) @Pattern(regexp = "[^\\x00-\\x1F\\x7F/\\\\]*") String fileName,
        @NotNull @Size(max = 100) @Pattern(regexp = "[A-Za-z0-9.+_-]+/[A-Za-z0-9.+_-]+") String mimeType,
        @NotNull @Positive Long sizeBytes) {
}
