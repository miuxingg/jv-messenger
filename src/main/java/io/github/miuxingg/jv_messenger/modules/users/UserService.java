package io.github.miuxingg.jv_messenger.modules.users;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.github.miuxingg.jv_messenger.modules.users.dto.FindUserByPagination;
import io.github.miuxingg.jv_messenger.modules.users.dto.UserResponse;
import io.github.miuxingg.jv_messenger.shared.dto.PageResponse;

@Service
public class UserService {
    private final UserRepository userRepository;

    public UserService(UserRepository userRepository){
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public ResponseEntity<PageResponse<UserResponse>> getUserByPagination(FindUserByPagination req){
        Pageable page = PageRequest.of(req.page()-1,req.pageSize() , Sort.by("name").and(Sort.by("id")));

        return ResponseEntity.ok(PageResponse.from(
                userRepository.findByNameStartingWith(req.name(), page).map(UserResponse::from)));
    }


}
