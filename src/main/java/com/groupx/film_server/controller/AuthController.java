package com.groupx.film_server.controller;

import com.groupx.film_server.dto.request.AuthLoginRequest;
import com.groupx.film_server.dto.request.AuthRegisterRequest;
import com.groupx.film_server.dto.request.OAuthLoginRequest;
import com.groupx.film_server.dto.response.ApiResponse;
import com.groupx.film_server.dto.response.AuthResponse;
import com.groupx.film_server.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<AuthResponse>> register(@Valid @RequestBody AuthRegisterRequest req){
        return ResponseEntity.ok(ApiResponse.ok("Đăng ký thành công", authService.register(req)));
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(@Valid @RequestBody AuthLoginRequest req){
        return ResponseEntity.ok(ApiResponse.ok("Đăng nhập thành công", authService.login(req)));
    }

    @PostMapping("/oauth")
    public ResponseEntity<ApiResponse<AuthResponse>> oauthLogin(@Valid @RequestBody OAuthLoginRequest req){
        return ResponseEntity.ok(ApiResponse.ok("Đăng nhập OAuth thành công", authService.oauthLogin(req)));
    }
}
