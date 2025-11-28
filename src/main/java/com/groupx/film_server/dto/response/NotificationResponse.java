package com.groupx.film_server.dto.response;

import com.groupx.film_server.enums.NotificationCategory;
import com.groupx.film_server.enums.NotificationChannel;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

/**
 * Dữ liệu trả về khi lấy danh sách hoặc chi tiết thông báo
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotificationResponse {
    private Long id;
    private UUID userId;
    private NotificationCategory category;
    private NotificationChannel channel;
    private String title;
    private String content;
    private boolean isRead;
    private Instant createdAt;
}
