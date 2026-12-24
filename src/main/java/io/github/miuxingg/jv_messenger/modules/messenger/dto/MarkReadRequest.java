package io.github.miuxingg.jv_messenger.modules.messenger.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record MarkReadRequest(@NotNull @Min(1) Long seq) {}