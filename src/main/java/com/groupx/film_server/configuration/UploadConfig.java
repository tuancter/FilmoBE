package com.groupx.film_server.configuration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Configuration
public class UploadConfig {
    @Bean(name = "uploadExecutor")
    public ExecutorService uploadExecutor() {
        // 3 threads by default
        return Executors.newFixedThreadPool(3);
    }
}
