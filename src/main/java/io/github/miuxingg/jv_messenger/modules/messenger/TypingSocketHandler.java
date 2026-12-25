package io.github.miuxingg.jv_messenger.modules.messenger;

import java.util.UUID;

import org.springframework.stereotype.Component;

import com.corundumstudio.socketio.SocketIOClient;
import com.corundumstudio.socketio.SocketIOServer;

import io.github.miuxingg.jv_messenger.modules.messenger.dto.TypingRequest;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;

/** Nhận event "typing" từ client và báo cho các thành viên khác. */
@Component
@RequiredArgsConstructor
public class TypingSocketHandler {
    private final SocketIOServer server;
    private final ConversationEventPublisher conversationEventPublisher;

    @PostConstruct
    void register() {
        server.addEventListener("typing", TypingRequest.class, (client, request, ack) -> onTyping(client, request));
    }

    private void onTyping(SocketIOClient client, TypingRequest request) {
        // userId do server gắn lúc xác thực token; client không có token thì không có
        UUID userId = client.get("userId");
        if (userId == null || request == null || request.conversationId() == null) {
            return;
        }
        conversationEventPublisher.publishTyping(userId, request.conversationId(), request.typing());
    }
}
