package io.github.miuxingg.jv_messenger.modules.attachments;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.github.miuxingg.jv_messenger.modules.attachments.dto.AttachmentResponse;
import io.github.miuxingg.jv_messenger.modules.attachments.dto.CreateAttachmentRequest;
import io.github.miuxingg.jv_messenger.modules.attachments.dto.CreateAttachmentResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/attachments")
@RequiredArgsConstructor
public class AttachmentController {
    private final AttachmentService attachmentService;

    @PostMapping
    public ResponseEntity<CreateAttachmentResponse> create(
            @AuthenticationPrincipal String userId,
            @Valid @RequestBody CreateAttachmentRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(attachmentService.create(UUID.fromString(userId), req));
    }

    @PostMapping("/{attachmentId}/complete")
    public ResponseEntity<AttachmentResponse> complete(
            @AuthenticationPrincipal String userId,
            @PathVariable UUID attachmentId) {
        return ResponseEntity.ok(attachmentService.complete(UUID.fromString(userId), attachmentId));
    }

    @GetMapping("/{attachmentId}/url")
    public ResponseEntity<AttachmentResponse> findOne(
            @AuthenticationPrincipal String userId,
            @PathVariable UUID attachmentId) {
        return ResponseEntity.ok(attachmentService.findOne(UUID.fromString(userId), attachmentId));
    }
}
