package com.groupx.film_server.repository;

import com.groupx.film_server.entity.Notification;
import com.groupx.film_server.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long>, JpaSpecificationExecutor<Notification> {
    List<Notification> findAllByUserOrderByCreatedAtDesc(User user);
    void deleteAllByUser(User user);
}
