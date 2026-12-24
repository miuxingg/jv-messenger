package io.github.miuxingg.jv_messenger.modules.messenger.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RenameGroupRequest(@Size(max = 50) @Pattern(regexp = "[^\\x00]*") String name) {
    
}
