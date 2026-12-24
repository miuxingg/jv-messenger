package io.github.miuxingg.jv_messenger.modules.messenger.dto;

import java.util.Set;
import java.util.UUID;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateGroupRequest(
        @Size(max = 50) @Pattern(regexp = "[^\\x00]*") String name,
        @NotEmpty @Size(max = 50) Set<@NotNull UUID> memberIds
) {
    
}
