package io.github.miuxingg.jv_messenger.modules.attachments.dto;

import java.time.Instant;
import java.util.UUID;

import io.github.miuxingg.jv_messenger.modules.attachments.AttachmentType;

/** thumbnailUrl là null khi không có thumbnail: client dùng url. Các URL hết hạn lúc urlExpiresAt. */
public record AttachmentResponse(
        UUID id, AttachmentType type, String fileName, String mimeType, long sizeBytes,
        Integer width, Integer height, String url, String thumbnailUrl, Instant urlExpiresAt) {
}
