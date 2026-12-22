package io.github.miuxingg.jv_messenger.modules.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
    @NotBlank
    @Size(min = 5, max = 25)
    String username,

    @NotBlank
    @Size(min = 5, max = 50)
    String password,

    @NotBlank
    @Size(min = 5, max = 25)
    String name
){}
