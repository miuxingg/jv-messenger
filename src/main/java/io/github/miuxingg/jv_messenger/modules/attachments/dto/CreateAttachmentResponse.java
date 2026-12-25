package io.github.miuxingg.jv_messenger.modules.attachments.dto;

import java.time.Instant;
import java.util.UUID;

/** Client gửi PUT nội dung file tới uploadUrl, với header Content-Type đúng bằng contentType. */
public record CreateAttachmentResponse(UUID id, String uploadUrl, String contentType, Instant expiresAt) {
}
