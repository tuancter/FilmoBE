package com.groupx.film_server.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class TopicRequest {
    @NotBlank(message = "Tên chủ đề không được để trống")
    private String name;
    private String description;
}
