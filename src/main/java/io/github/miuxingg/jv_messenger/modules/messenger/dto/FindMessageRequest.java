package io.github.miuxingg.jv_messenger.modules.messenger.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record FindMessageRequest(
    Long beforeSeq,
    Long afterSeq,
    @Min(1) @Max(50) Integer limit) {
    public FindMessageRequest {
        if (limit == null) limit = 30;
    }
}
