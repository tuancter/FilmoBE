package com.groupx.film_server.dto.response;

import lombok.Data;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Data
public class ActorResponse {
    private UUID id;
    private String name;
    private String avatarURL;
    private String bio;
    private LocalDate birthday;
    private String nationality;
    private String sex;
    private Instant createdAt;
    private Instant updatedAt;
}
