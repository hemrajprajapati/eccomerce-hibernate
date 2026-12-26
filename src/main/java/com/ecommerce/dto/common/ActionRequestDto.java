package com.ecommerce.dto.common;

/** Which action a POST asks for, on URLs that offer several. The action's own fields are in its own DTO. */
public record ActionRequestDto(String action) {

    public ActionRequestDto {
        action = Texts.orEmpty(action);
    }
}
