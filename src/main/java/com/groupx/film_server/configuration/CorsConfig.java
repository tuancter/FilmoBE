package com.groupx.film_server.configuration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
public class CorsConfig {

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();

        // Cho phép frontend React ở localhost:3000
        config.setAllowedOrigins(List.of("http://localhost:3000"));

        // Các method HTTP cho phép
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS"));

        // Các header cho phép gửi lên
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept"));

        // Cho phép gửi cookie/Authorization header
        config.setAllowCredentials(true);

        // Thời gian cache cấu hình CORS (giảm preflight request)
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
