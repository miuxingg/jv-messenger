package io.github.miuxingg.jv_messenger.config;

import java.util.Map;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.corundumstudio.socketio.AuthTokenResult;
import com.corundumstudio.socketio.SocketIOServer;
import com.corundumstudio.socketio.protocol.JacksonJsonSupport;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import io.github.miuxingg.jv_messenger.modules.auth.JwtService;
import io.github.miuxingg.jv_messenger.modules.users.UserRepository;
import io.jsonwebtoken.JwtException;

@Configuration
public class SocketIoConfig {

    @Value("${app.socket.port}")
    int SOCKET_PORT;

    @Value("${app.socket.origin}")
    String SOCKET_ORIGIN;

    @Bean(initMethod = "start", destroyMethod = "stop")
    SocketIOServer socketIOServer(JwtService jwtService, UserRepository userRepository) {
        var config = new com.corundumstudio.socketio.Configuration();
        config.setPort(SOCKET_PORT);
        config.setOrigin(SOCKET_ORIGIN);
        // Nếu không, khởi động lại khi còn client đang nối sẽ lỗi "Address already in use"
        config.getSocketConfig().setReuseAddress(true);
        config.setJsonSupport(new JacksonJsonSupport(new JavaTimeModule()) {
            @Override
            protected void init(ObjectMapper mapper) {
                super.init(mapper);
                mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
            }
        });

        var server = new SocketIOServer(config);

        server.addNamespace("").addAuthTokenListener((auth, client) -> {
            if (auth instanceof Map<?, ?> map && map.get("token") instanceof String token) {
                try {
                    UUID userId = UUID.fromString(jwtService.validate(token).getSubject());
                    if (userRepository.existsById(userId)) {
                        client.set("userId", userId); // để biết ai gửi event lên
                        client.joinRoom("user:" + userId);
                        client.joinRoom("authenticated"); // room chung để gửi tất cả
                        return AuthTokenResult.AuthTokenResultSuccess;
                    }
                } catch (JwtException | IllegalArgumentException ex) {
                    // token sai: rơi xuống dưới
                }
            }
            return new AuthTokenResult(false, Map.of("message", "UNAUTHORIZED"));
        });

        return server;
    }
}
