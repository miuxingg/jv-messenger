package io.github.miuxingg.jv_messenger.modules.messenger;

import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.github.miuxingg.jv_messenger.modules.messenger.dto.ConversationDetailResponse;
import io.github.miuxingg.jv_messenger.modules.messenger.dto.ConversationPageResponse;
import io.github.miuxingg.jv_messenger.modules.messenger.dto.DirectConversationResponse;
import io.github.miuxingg.jv_messenger.modules.messenger.dto.FindConversationRequest;
import io.github.miuxingg.jv_messenger.modules.messenger.dto.MarkReadRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/conversation")
@RequiredArgsConstructor
public class ConversationController {
    private final ConversationService conversationService;

    @GetMapping("/direct")
    public ResponseEntity<DirectConversationResponse> findDirect(
            @AuthenticationPrincipal String userId,
            @RequestParam("userId") UUID otherUserId) {
        return ResponseEntity.ok(conversationService.findDirect(UUID.fromString(userId), otherUserId));
    }

    @GetMapping
    public ResponseEntity<ConversationPageResponse> findMine(
            @AuthenticationPrincipal String userId,
            @Valid @ModelAttribute FindConversationRequest req) {
        return ResponseEntity.ok(conversationService.findMine(UUID.fromString(userId), req));
    }

    @PutMapping("/{conversationId}/read")
    public ResponseEntity<Void> markRead(
            @AuthenticationPrincipal String userId,
            @PathVariable UUID conversationId,
            @Valid @RequestBody MarkReadRequest req) {
        conversationService.markRead(UUID.fromString(userId), conversationId, req.seq());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{conversationId}")
    public ResponseEntity<ConversationDetailResponse> findDetail(
            @AuthenticationPrincipal String userId,
            @PathVariable UUID conversationId) {
        return ResponseEntity.ok(conversationService.findDetail(UUID.fromString(userId), conversationId));
    }
}
