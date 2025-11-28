package com.groupx.film_server.entity;

import com.groupx.film_server.enums.NotificationCategory;
import com.groupx.film_server.enums.NotificationChannel;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "notifications")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Notification {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // user nhận thông báo, null nếu gửi toàn bộ
    @ManyToOne
    @JoinColumn(name = "user_id")
    private User user;

    @Enumerated(EnumType.STRING)
    private NotificationCategory category = NotificationCategory.SYSTEM;

    @Enumerated(EnumType.STRING)
    private NotificationChannel channel = NotificationChannel.IN_APP;

    private String title;

    @Lob
    private String content;

    @Column(name = "is_read", nullable = false)
    private boolean isRead = false;

    private Instant createdAt = Instant.now();
}
