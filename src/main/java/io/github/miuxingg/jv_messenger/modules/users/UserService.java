package io.github.miuxingg.jv_messenger.modules.users;

import java.util.UUID;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.github.miuxingg.jv_messenger.modules.users.dto.FindUserByPagination;
import io.github.miuxingg.jv_messenger.modules.users.dto.UpdateMeRequest;
import io.github.miuxingg.jv_messenger.modules.users.dto.UserResponse;
import io.github.miuxingg.jv_messenger.shared.dto.PageResponse;
import io.github.miuxingg.jv_messenger.shared.exception.AppException;
import io.github.miuxingg.jv_messenger.shared.exception.ErrorCode;

@Service
public class UserService {
    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public ResponseEntity<PageResponse<UserResponse>> getUserByPagination(FindUserByPagination req) {
        Pageable page = PageRequest.of(req.page() - 1, req.pageSize(), Sort.by("name").and(Sort.by("id")));

        return ResponseEntity.ok(PageResponse.from(
                userRepository.findByNameStartingWith(req.name(), page).map(UserResponse::from)));
    }

    @Transactional(readOnly = true)
    public UserResponse getUserById(String userId) {
        return UserResponse.from(userRepository.findById(UUID.fromString(userId))
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND)));
    }

    @Transactional
    public UserResponse updateMe(String userId, UpdateMeRequest req) {
        UserEntity user = userRepository.findById(UUID.fromString(userId))
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));
        if (req.name() != null) {
            user.rename(req.name().trim());
        }
        if (req.avatar() != null) {
            user.changeAvatar(req.avatar());
        }
        return UserResponse.from(user);
    }

}
