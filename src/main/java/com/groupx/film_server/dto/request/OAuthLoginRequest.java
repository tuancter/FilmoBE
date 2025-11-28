package com.groupx.film_server.dto.request;

import com.groupx.film_server.enums.OAuthProvider;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class OAuthLoginRequest {
    @NotNull(message = "Provider không được để trống")
    private OAuthProvider provider;

    @NotBlank(message = "ProviderId không được để trống")
    private String providerId;

    private String email;
    private String displayName;
    private String avatarURL;
}
