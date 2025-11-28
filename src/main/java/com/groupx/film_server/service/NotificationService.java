package com.groupx.film_server.service;

import com.groupx.film_server.dto.request.NotificationRequest;
import com.groupx.film_server.dto.response.NotificationResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

/**
 * Quản lý logic thông báo cho người dùng và admin
 */
public interface NotificationService {

    // tạo mới 1 thông báo (cho 1 user hoặc broadcast)
    void create(NotificationRequest request);

    // lấy danh sách thông báo của 1 user (phân trang, filter)
    Page<NotificationResponse> getAllByUser(UUID userId, String keyword, Pageable pageable);

    // đánh dấu 1 hoặc nhiều thông báo là đã đọc
    void markAsRead(List<Long> ids);

    // xóa thông báo
    void deleteById(Long id, UUID userId);
}
