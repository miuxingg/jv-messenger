package io.github.miuxingg.jv_messenger.modules.service;

import java.util.List;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import com.corundumstudio.socketio.SocketIOServer;

import io.github.miuxingg.jv_messenger.modules.service.dto.CreatedEvent;
import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class SocketListener {
    private final SocketIOServer server;

    // Chạy sau khi DB đã commit, hoặc chạy ngay nếu không có transaction
    @TransactionalEventListener(fallbackExecution = true)
    public void onEvent(CreatedEvent<?> event) {
        // __to__ = null: gửi cho mọi user đã đăng nhập
        List<String> rooms = event.__to__() != null ? event.__to__() : List.of("authenticated");
        rooms.forEach(room -> server.getRoomOperations(room).sendEvent(event.event(), event.data()));
    }
}
