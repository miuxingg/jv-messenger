package io.github.miuxingg.jv_messenger.modules.messenger.dto;

import java.util.List;

public record ConversationPageResponse(List<ConversationResponse> items, boolean hasMore) {}