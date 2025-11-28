package com.groupx.film_server.dto.request;

import com.groupx.film_server.enums.NotificationCategory;
import lombok.*;

import java.util.UUID;

/**
 * Dữ liệu khi tạo thông báo mới (admin hoặc hệ thống)
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotificationRequest {
    private UUID userId;                       // nếu null -> gửi toàn bộ user
    private NotificationCategory category;     // loại thông báo
    private String title;                      // tiêu đề thông báo
    private String content;                    // nội dung chi tiết
}
