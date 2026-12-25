package io.github.miuxingg.jv_messenger.modules.messenger;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Component;

import io.github.miuxingg.jv_messenger.modules.attachments.AttachmentService;
import io.github.miuxingg.jv_messenger.modules.attachments.dto.AttachmentResponse;
import io.github.miuxingg.jv_messenger.modules.messenger.constants.MessageType;
import io.github.miuxingg.jv_messenger.modules.messenger.dto.MessageResponse;
import io.github.miuxingg.jv_messenger.modules.messenger.entities.MessageEntity;
import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class MessageMapper {
    private final AttachmentService attachmentService;

    public MessageResponse toResponse(MessageEntity message) {
        return toResponses(List.of(message)).getFirst();
    }

    public List<MessageResponse> toResponses(List<MessageEntity> messages) {
        List<UUID> ids = messages.stream()
                .filter(m -> m.getType() == MessageType.TEXT && m.getDeletedAt() == null)
                .map(MessageEntity::getId)
                .toList();
        Map<UUID, List<AttachmentResponse>> attachments = attachmentService.findByMessageIds(ids);
        return messages.stream()
                .map(m -> MessageResponse.from(m, attachments.getOrDefault(m.getId(), List.of())))
                .toList();
    }
}
