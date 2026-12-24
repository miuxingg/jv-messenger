package io.github.miuxingg.jv_messenger.modules.messenger.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record EditMessageRequest(
        @NotBlank @Size(max = 5000) @Pattern(regexp = "[^\\x00]*") String content) {
}