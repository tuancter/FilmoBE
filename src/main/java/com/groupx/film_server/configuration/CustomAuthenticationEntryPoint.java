package com.groupx.film_server.configuration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.groupx.film_server.dto.response.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class CustomAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public void commence(
            HttpServletRequest request,
            HttpServletResponse response,
            org.springframework.security.core.AuthenticationException authException
    ) throws IOException {
        response.setContentType("application/json;charset=UTF-8");
        response.setStatus(HttpStatus.UNAUTHORIZED.value());

        String msg = (String) request.getAttribute("jwt_error");
        if (msg == null) {
            msg = "Bạn cần đăng nhập để truy cập tài nguyên này";
        }

        ApiResponse<Object> apiResponse = ApiResponse.error(msg);

        response.getWriter().write(objectMapper.writeValueAsString(apiResponse));
    }
}
