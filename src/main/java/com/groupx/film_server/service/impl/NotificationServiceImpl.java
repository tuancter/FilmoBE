package com.groupx.film_server.service.impl;

import com.groupx.film_server.dto.request.NotificationRequest;
import com.groupx.film_server.dto.response.NotificationResponse;
import com.groupx.film_server.entity.Notification;
import com.groupx.film_server.entity.User;
import com.groupx.film_server.enums.NotificationChannel;
import com.groupx.film_server.exception.AppException;
import com.groupx.film_server.mapper.NotificationMapper;
import com.groupx.film_server.repository.NotificationRepository;
import com.groupx.film_server.repository.UserRepository;
import com.groupx.film_server.service.NotificationService;
import com.groupx.film_server.util.specifications.NotificationSpecification;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Triển khai logic gửi, đọc, xóa thông báo
 */
@Service
@RequiredArgsConstructor
public class NotificationServiceImpl implements NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final NotificationMapper notificationMapper;

    @Override
    public void create(NotificationRequest request) {
        // nếu userId null => gửi toàn bộ user
        if (request.getUserId() == null) {
            List<User> users = userRepository.findAll();
            List<Notification> notifications = users.stream().map(u -> Notification.builder()
                    .user(u)
                    .category(request.getCategory())
                    .channel(NotificationChannel.IN_APP)
                    .title(request.getTitle())
                    .content(request.getContent())
                    .isRead(false)
                    .createdAt(Instant.now())
                    .build()).toList();
            notificationRepository.saveAll(notifications);
            return;
        }

        User user = userRepository.findById(request.getUserId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy người dùng"));
        Notification notification = Notification.builder()
                .user(user)
                .category(request.getCategory())
                .channel(NotificationChannel.IN_APP)
                .title(request.getTitle())
                .content(request.getContent())
                .isRead(false)
                .createdAt(Instant.now())
                .build();
        notificationRepository.save(notification);
    }

    @Override
    public Page<NotificationResponse> getAllByUser(UUID userId, String keyword, Pageable pageable) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy người dùng"));
        Page<Notification> page = notificationRepository.findAll(
                NotificationSpecification.filterByUserAndKeyword(user, keyword), pageable);
        return page.map(notificationMapper::toResponse);
    }

    @Override
    public void markAsRead(List<Long> ids) {
        List<Notification> notifications = notificationRepository.findAllById(ids);
        notifications.forEach(n -> n.setRead(true));
        notificationRepository.saveAll(notifications);
    }

    @Override
    public void deleteById(Long id, UUID userId) {
        Notification notification = notificationRepository.findById(id)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy thông báo"));
        if (notification.getUser() == null || !notification.getUser().getId().equals(userId)) {
            throw new AppException(HttpStatus.FORBIDDEN, "Không thể xóa thông báo của người khác");
        }
        notificationRepository.delete(notification);
    }
}
