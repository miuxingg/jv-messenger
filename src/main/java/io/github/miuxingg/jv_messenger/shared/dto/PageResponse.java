package io.github.miuxingg.jv_messenger.shared.dto;

import java.util.List;

import org.springframework.data.domain.Page;

public record PageResponse<T>(long total, List<T> items) {
    public static <T> PageResponse<T> from(Page<T> page) {
        return new PageResponse<>(page.getTotalElements(), page.getContent());
    }
}