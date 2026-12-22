package io.github.miuxingg.jv_messenger.modules.users.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record FindUserByPagination(
    String name,
    @Min(1)
    Integer page,
    @Min(1)
    @Max(100)
    Integer pageSize
) {
    public FindUserByPagination{
        if(name == null) name = "";
        if(page == null) page = 1;
        if(pageSize == null) pageSize = 20;
    }
}
