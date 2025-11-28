package com.groupx.film_server.service;

import com.groupx.film_server.dto.request.AuthLoginRequest;
import com.groupx.film_server.dto.request.AuthRegisterRequest;
import com.groupx.film_server.dto.request.OAuthLoginRequest;
import com.groupx.film_server.dto.response.AuthResponse;

public interface AuthService {
    AuthResponse register(AuthRegisterRequest req);
    AuthResponse login(AuthLoginRequest req);
    AuthResponse oauthLogin(OAuthLoginRequest req);
}
