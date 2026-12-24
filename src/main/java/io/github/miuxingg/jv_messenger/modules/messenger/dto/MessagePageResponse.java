package io.github.miuxingg.jv_messenger.modules.messenger.dto;

import java.util.List;

public record MessagePageResponse(List<MessageResponse> items, boolean hasMore) {
    
}
