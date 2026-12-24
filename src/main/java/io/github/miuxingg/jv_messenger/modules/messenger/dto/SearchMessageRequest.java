package io.github.miuxingg.jv_messenger.modules.messenger.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record SearchMessageRequest(
        @NotBlank @Size(max = 100) @Pattern(regexp = "[^\\x00]*") String q,
        Long beforeSeq,
        @Min(1) @Max(50) Integer limit) {

    public SearchMessageRequest {
        if (beforeSeq == null)
            beforeSeq = Long.MAX_VALUE;
        if (limit == null)
            limit = 20;
    }
}