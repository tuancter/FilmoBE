package com.groupx.film_server.dto.response;

import lombok.Data;

@Data
public class AuthResponse {
    private String accessToken;
    private UserResponse user;
}
