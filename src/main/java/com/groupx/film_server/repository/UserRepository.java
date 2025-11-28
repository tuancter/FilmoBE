package com.groupx.film_server.repository;

import com.groupx.film_server.entity.User;
import com.groupx.film_server.enums.OAuthProvider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {
    Optional<User> findByUsername(String username);
    Optional<User> findByProviderAndProviderId(OAuthProvider provider, String providerId);
    boolean existsByUsername(String username);
    Page<User> findByUsernameContainingIgnoreCaseOrDisplayNameContainingIgnoreCaseOrEmailContainingIgnoreCase(String u, String d, String e, Pageable pageable);

    // Đếm user tạo trong khoảng
    long countByCreatedAtBetween(Instant start, Instant end);

    // Đếm user có lastLogin after (active users - last 30 days)
    long countByLastLoginAfter(Instant since);

    // Đếm user có lastLogin between start và end (dùng khi general áp dụng khoảng thời gian)
    long countByLastLoginBetween(Instant start, Instant end);

    // Thống kê new users theo ngày
    @Query("SELECT FUNCTION('DATE', u.createdAt) AS d, COUNT(u) FROM User u WHERE u.createdAt BETWEEN :start AND :end GROUP BY FUNCTION('DATE', u.createdAt) ORDER BY FUNCTION('DATE', u.createdAt)")
    List<Object[]> newUsersByDay(Instant start, Instant end);

    // Thống kê new users theo tháng (format 'yyyy-MM')
    @Query("SELECT FUNCTION('DATE_FORMAT', u.createdAt, '%Y-%m') AS m, COUNT(u) FROM User u WHERE u.createdAt BETWEEN :start AND :end GROUP BY m ORDER BY FUNCTION('DATE_FORMAT', u.createdAt, '%Y-%m')")
    List<Object[]> newUsersByMonth(Instant start, Instant end);

}
