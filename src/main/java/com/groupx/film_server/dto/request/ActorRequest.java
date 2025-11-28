package com.groupx.film_server.dto.request;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.groupx.film_server.enums.Sex;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.time.LocalDate;

@Data
public class ActorRequest {

    @NotBlank(message = "Tên diễn viên không được để trống")
    private String name;

    private String avatarURL;

    private String bio;

    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd")
    private LocalDate birthday;

    private String nationality;

    private Sex sex;
}
