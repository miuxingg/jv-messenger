package io.github.miuxingg.jv_messenger.modules.messenger;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.github.miuxingg.jv_messenger.modules.messenger.dto.AddMembersRequest;
import io.github.miuxingg.jv_messenger.modules.messenger.dto.ConversationDetailResponse;
import io.github.miuxingg.jv_messenger.modules.messenger.dto.CreateGroupRequest;
import io.github.miuxingg.jv_messenger.modules.messenger.dto.RenameGroupRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/conversation")
@RequiredArgsConstructor
public class GroupController {
    private final GroupService groupService;

    @PostMapping
    public ResponseEntity<ConversationDetailResponse> create(
            @AuthenticationPrincipal String userId,
            @Valid @RequestBody CreateGroupRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(groupService.create(UUID.fromString(userId), req));
    }

    @PatchMapping("/{conversationId}")
    public ResponseEntity<ConversationDetailResponse> rename(
            @AuthenticationPrincipal String userId,
            @PathVariable UUID conversationId,
            @Valid @RequestBody RenameGroupRequest req) {
        return ResponseEntity.ok(groupService.rename(UUID.fromString(userId), conversationId, req));
    }

    @PostMapping("/{conversationId}/members")
    public ResponseEntity<ConversationDetailResponse> addMembers(
            @AuthenticationPrincipal String userId,
            @PathVariable UUID conversationId,
            @Valid @RequestBody AddMembersRequest req) {
        return ResponseEntity.ok(groupService.addMembers(UUID.fromString(userId), conversationId, req));
    }

    @DeleteMapping("/{conversationId}/members/me")
    public ResponseEntity<Void> leave(
            @AuthenticationPrincipal String userId,
            @PathVariable UUID conversationId) {
        groupService.leave(UUID.fromString(userId), conversationId);
        return ResponseEntity.noContent().build();
    }
}