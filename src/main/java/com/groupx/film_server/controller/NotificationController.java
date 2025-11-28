package com.groupx.film_server.controller;

import com.groupx.film_server.dto.request.NotificationRequest;
import com.groupx.film_server.dto.response.ApiResponse;
import com.groupx.film_server.dto.response.NotificationResponse;
import com.groupx.film_server.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * Quản lý thông báo (user + admin)
 */
@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    // lấy danh sách thông báo của user
    @GetMapping
    public ResponseEntity<ApiResponse<Page<NotificationResponse>>> getAllByUser(
            @RequestParam UUID userId,
            @RequestParam(required = false) String keyword,
            Pageable pageable
    ) {
        Page<NotificationResponse> result = notificationService.getAllByUser(userId, keyword, pageable);
        return ResponseEntity.ok(new ApiResponse<>(true, "Lấy danh sách thông báo thành công", result));
    }

    // tạo mới thông báo (admin hoặc hệ thống)
    @PostMapping
    public ResponseEntity<ApiResponse<String>> create(@RequestBody NotificationRequest request) {
        notificationService.create(request);
        return ResponseEntity.ok(new ApiResponse<>(true, "Tạo thông báo thành công", null));
    }

    // đánh dấu đã đọc
    @PostMapping("/mark-read")
    public ResponseEntity<ApiResponse<String>> markAsRead(@RequestBody List<Long> ids) {
        notificationService.markAsRead(ids);
        return ResponseEntity.ok(new ApiResponse<>(true, "Đã đánh dấu là đã đọc", null));
    }

    // xóa thông báo
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<String>> delete(@PathVariable Long id, @RequestParam UUID userId) {
        notificationService.deleteById(id, userId);
        return ResponseEntity.ok(new ApiResponse<>(true, "Xóa thông báo thành công", null));
    }
}
