package io.github.miuxingg.jv_messenger.modules.users.dto;

import java.util.UUID;

import io.github.miuxingg.jv_messenger.modules.users.UserEntity;

public record UserResponse(UUID id, String name, String avatar) {
    public static  UserResponse from(UserEntity userEntity){
        return new UserResponse(userEntity.getId(), userEntity.getName(), userEntity.getAvatar());
    }
}
