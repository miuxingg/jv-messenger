package io.github.miuxingg.jv_messenger.modules.service.dto;

import java.util.List;

public record CreatedEvent<T>(List<String> __to__, String event, T data) {
}
