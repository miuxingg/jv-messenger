package io.github.miuxingg.jv_messenger.modules.users;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.github.miuxingg.jv_messenger.modules.users.dto.FindUserByPagination;
import io.github.miuxingg.jv_messenger.modules.users.dto.UpdateMeRequest;
import io.github.miuxingg.jv_messenger.modules.users.dto.UserResponse;
import io.github.miuxingg.jv_messenger.shared.dto.PageResponse;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/user")
public class UserController {
    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/me")
    public ResponseEntity<UserResponse> me(@AuthenticationPrincipal String userId) {
        return ResponseEntity.ok(this.userService.getUserById(userId));
    }

    @PatchMapping("/me")
    public ResponseEntity<UserResponse> updateMe(
            @AuthenticationPrincipal String userId,
            @Valid @RequestBody UpdateMeRequest req) {
        return ResponseEntity.ok(this.userService.updateMe(userId, req));
    }

    @GetMapping
    public ResponseEntity<PageResponse<UserResponse>> getUserByPagination(
            @Valid @ModelAttribute FindUserByPagination req) {
        return this.userService.getUserByPagination(req);
    }
}
