package com.groupx.film_server.dto.response;

import com.groupx.film_server.enums.OAuthProvider;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Data
public class UserResponse {
    private UUID id;
    private String username;
    private String email;
    private String displayName;
    private String avatarURL;
    private String bio;
    private String sex;
    private String address;
    private String role;
    private String status;
    private OAuthProvider provider;
    private Instant lastLogin;
    private BigDecimal balance;
    private String currentPlan;
    private Instant createdAt;
    private Instant updatedAt;
}
