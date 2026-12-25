package io.github.miuxingg.jv_messenger.modules.messenger;

import java.util.List;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import io.github.miuxingg.jv_messenger.modules.messenger.dto.ConversationEventResponse;
import io.github.miuxingg.jv_messenger.modules.messenger.dto.TypingResponse;
import io.github.miuxingg.jv_messenger.modules.service.dto.CreatedEvent;
import lombok.RequiredArgsConstructor;

/** Gửi sự kiện của hội thoại qua socket, sau khi transaction commit. */
@Component
@RequiredArgsConstructor
public class ConversationEventPublisher {
    private final ConversationMemberRepository conversationMemberRepository;
    private final ApplicationEventPublisher eventPublisher;

    // Gửi event tới mọi thành viên còn trong hội thoại
    public void publishToMembers(UUID conversationId, String event, Object data) {
        List<String> rooms = conversationMemberRepository.findActiveMembers(List.of(conversationId)).stream()
                .map(m -> room(m.getId().getUserId()))
                .toList();
        eventPublisher.publishEvent(new CreatedEvent<>(rooms, event, data));
    }

    // Chỉ gửi id: tên, thành viên và số tin chưa đọc khác nhau với từng người nên client tự tải lại
    public void publishToMembers(UUID conversationId, String event) {
        publishToMembers(conversationId, event, new ConversationEventResponse(conversationId));
    }

    public void publishToUser(UUID userId, UUID conversationId, String event) {
        eventPublisher.publishEvent(
                new CreatedEvent<>(List.of(room(userId)), event, new ConversationEventResponse(conversationId)));
    }

    // Báo cho các thành viên khác; người gửi không còn trong hội thoại thì bỏ qua
    public void publishTyping(UUID userId, UUID conversationId, boolean typing) {
        List<UUID> memberIds = conversationMemberRepository.findActiveMembers(List.of(conversationId)).stream()
                .map(m -> m.getId().getUserId())
                .toList();
        if (!memberIds.contains(userId)) {
            return;
        }
        List<String> rooms = memberIds.stream().filter(id -> !id.equals(userId)).map(id -> room(id)).toList();
        eventPublisher.publishEvent(new CreatedEvent<>(rooms, "conversation:typing",
                new TypingResponse(conversationId, userId, typing)));
    }

    private static String room(UUID userId) {
        return "user:" + userId;
    }
}
