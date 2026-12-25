package io.github.miuxingg.jv_messenger.shared.storage;

import java.time.Instant;

public record PresignedUrl(String url, Instant expiresAt) {
}
