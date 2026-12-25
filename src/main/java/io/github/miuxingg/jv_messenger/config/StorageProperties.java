package io.github.miuxingg.jv_messenger.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

@ConfigurationProperties(prefix = "app.storage")
public record StorageProperties(String endpoint, String bucket, String accessKey, String secretKey,
        Duration uploadUrlTtl, Duration downloadUrlTtl) {

    public boolean isConfigured() {
        return StringUtils.hasText(endpoint) && StringUtils.hasText(bucket)
                && StringUtils.hasText(accessKey) && StringUtils.hasText(secretKey);
    }
}
