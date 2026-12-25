package io.github.miuxingg.jv_messenger.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;

@ConfigurationProperties(prefix = "app.attachment")
public record AttachmentProperties(DataSize maxImageSize, DataSize maxFileSize, Duration unusedTtl) {}
