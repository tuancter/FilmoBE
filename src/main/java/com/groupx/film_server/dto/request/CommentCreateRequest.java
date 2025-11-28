package com.groupx.film_server.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.UUID;

@Data
public class CommentCreateRequest {
    @NotBlank(message = "Nội dung bình luận không được để trống")
    private String content;
    private UUID parentId;
}
