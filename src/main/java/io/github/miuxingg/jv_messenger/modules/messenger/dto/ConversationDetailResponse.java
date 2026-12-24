package io.github.miuxingg.jv_messenger.modules.messenger.dto;

import java.util.List;

public record ConversationDetailResponse(ConversationResponse conversation, List<MemberResponse> members) {
}