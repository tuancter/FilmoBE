package com.groupx.film_server.repository;

import com.groupx.film_server.entity.Transaction;
import com.groupx.film_server.entity.User;
import com.groupx.film_server.enums.TransactionStatus;
import com.groupx.film_server.enums.TransactionType;
import jakarta.transaction.Transactional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TransactionRepository extends JpaRepository<Transaction, Long>, JpaSpecificationExecutor<Transaction> {
    List<Transaction> findAllByUserOrderByCreatedAtDesc(User user);
    Optional<Transaction> findByVnPayTxnRef(String vnPayTxnRef);
    List<Transaction> findAllByTypeAndStatus(TransactionType type, TransactionStatus status);

    @Modifying
    @Transactional
    @Query("UPDATE Transaction t SET t.user = null WHERE t.user.id = :userId")
    void setUserNullByUserId(@Param("userId") UUID userId);

    // Tổng doanh thu (status = SUCCESS)
    @Query("SELECT COALESCE(SUM(t.amount), 0) FROM Transaction t WHERE t.status = 'SUCCESS'")
    BigDecimal sumAllRevenue();

    // Tổng doanh thu theo khoảng
    @Query("SELECT COALESCE(SUM(t.amount), 0) FROM Transaction t WHERE t.status = 'SUCCESS' AND t.createdAt BETWEEN :start AND :end")
    BigDecimal sumRevenueBetween(Instant start, Instant end);

    // Revenue grouped by day
    @Query("SELECT FUNCTION('DATE', t.createdAt) AS d, COALESCE(SUM(t.amount),0) FROM Transaction t WHERE t.status = 'SUCCESS' AND t.createdAt BETWEEN :start AND :end GROUP BY FUNCTION('DATE', t.createdAt) ORDER BY FUNCTION('DATE', t.createdAt)")
    List<Object[]> revenueByDay(Instant start, Instant end);

    // Revenue grouped by month (yyyy-MM)
    @Query("SELECT FUNCTION('DATE_FORMAT', t.createdAt, '%Y-%m') AS m, COALESCE(SUM(t.amount),0) FROM Transaction t WHERE t.status = 'SUCCESS' AND t.createdAt BETWEEN :start AND :end GROUP BY m ORDER BY FUNCTION('DATE_FORMAT', t.createdAt, '%Y-%m')")
    List<Object[]> revenueByMonth(Instant start, Instant end);

    // Đếm transactions trong khoảng
    long countByCreatedAtBetween(Instant start, Instant end);
}
