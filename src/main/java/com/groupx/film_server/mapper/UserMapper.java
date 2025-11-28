package com.groupx.film_server.mapper;

import com.groupx.film_server.dto.response.UserResponse;
import com.groupx.film_server.entity.User;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface UserMapper {
    UserResponse toResponse(User user);
}
