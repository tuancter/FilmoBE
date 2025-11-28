package com.groupx.film_server.mapper;

import com.groupx.film_server.dto.response.CommentResponse;
import com.groupx.film_server.dto.response.UserResponse;
import com.groupx.film_server.entity.Comment;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;

import java.util.UUID;

@Mapper(componentModel = "spring")
public interface CommentMapper {

    @Mapping(target = "user", source = "userId", qualifiedByName = "mapUser")
    CommentResponse toResponse(Comment comment);

    @Named("mapUser")
    default UserResponse mapUser(UUID userId) {
        if (userId == null) return null;
        UserResponse user = new UserResponse();
        user.setId(userId);
        // 🔸 chỉ set ID — phần chi tiết sẽ bổ sung ở Service (load từ userRepo)
        return user;
    }
}
