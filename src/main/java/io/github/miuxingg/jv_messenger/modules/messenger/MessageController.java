package io.github.miuxingg.jv_messenger.modules.messenger;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.github.miuxingg.jv_messenger.modules.messenger.dto.EditMessageRequest;
import io.github.miuxingg.jv_messenger.modules.messenger.dto.FindMessageRequest;
import io.github.miuxingg.jv_messenger.modules.messenger.dto.MessagePageResponse;
import io.github.miuxingg.jv_messenger.modules.messenger.dto.MessageResponse;
import io.github.miuxingg.jv_messenger.modules.messenger.dto.SearchMessageRequest;
import io.github.miuxingg.jv_messenger.modules.messenger.dto.SendDirectMessageRequest;
import io.github.miuxingg.jv_messenger.modules.messenger.dto.SendMessageRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/conversation")
@RequiredArgsConstructor
public class MessageController {
    private final MessageService messageService;

    @PostMapping("/{conversationId}/messages")
    public ResponseEntity<MessageResponse> send(
            @AuthenticationPrincipal String userId,
            @PathVariable UUID conversationId,
            @Valid @RequestBody SendMessageRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(messageService.send(UUID.fromString(userId), conversationId, req));
    }

    @GetMapping("/{conversationId}/messages")
    public ResponseEntity<MessagePageResponse> findListMessage(
            @AuthenticationPrincipal String userId,
            @PathVariable UUID conversationId,
            @Valid @ModelAttribute FindMessageRequest req) {
        return ResponseEntity.ok(messageService.findListMessage(UUID.fromString(userId), conversationId, req));
    }

    @PostMapping("/direct/messages")
    public ResponseEntity<MessageResponse> sendDirect(
            @AuthenticationPrincipal String userId,
            @Valid @RequestBody SendDirectMessageRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(messageService.sendDirect(UUID.fromString(userId), req));
    }

    @PatchMapping("/{conversationId}/messages/{messageId}")
    public ResponseEntity<MessageResponse> editMessage(
            @AuthenticationPrincipal String userId,
            @PathVariable UUID conversationId,
            @PathVariable UUID messageId,
            @Valid @RequestBody EditMessageRequest req) {
        return ResponseEntity.ok(messageService.editMessage(UUID.fromString(userId), conversationId, messageId, req));
    }

    @DeleteMapping("/{conversationId}/messages/{messageId}")
    public ResponseEntity<Void> deleteMessage(
            @AuthenticationPrincipal String userId,
            @PathVariable UUID conversationId,
            @PathVariable UUID messageId) {
        messageService.deleteMessage(UUID.fromString(userId), conversationId, messageId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{conversationId}/messages/search")
    public ResponseEntity<MessagePageResponse> search(
            @AuthenticationPrincipal String userId,
            @PathVariable UUID conversationId,
            @Valid @ModelAttribute SearchMessageRequest req) {
        return ResponseEntity.ok(messageService.search(UUID.fromString(userId), conversationId, req));
    }
}
