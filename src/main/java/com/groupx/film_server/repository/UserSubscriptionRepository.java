package com.groupx.film_server.repository;

import com.groupx.film_server.entity.SubscriptionPlan;
import com.groupx.film_server.entity.User;
import com.groupx.film_server.entity.UserSubscription;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface UserSubscriptionRepository extends JpaRepository<UserSubscription, Long>, JpaSpecificationExecutor<UserSubscription> {
    List<UserSubscription> findAllByPlanAndActiveTrue(SubscriptionPlan plan);
    Optional<UserSubscription> findTopByUserAndActiveTrueOrderByExpireAtDesc(User user);
    List<UserSubscription> findAllByActiveTrueAndExpireAtBefore(Instant time);
    List<UserSubscription> findAllByActiveTrueAndUser(User user);

    // Đếm userSubscriptions active tổng
    long countByActiveTrue();

    // Đếm distinct users who have active subscriptions excluding a plan code
    @Query("SELECT COUNT(DISTINCT us.user.id) FROM UserSubscription us WHERE us.active = true AND us.plan.code <> :excludeCode")
    long countDistinctUserByActiveTrueAndPlanCodeNot(String excludeCode);

    // Đếm distinct users who have active subscriptions excluding a plan code trong khoảng thời gian
    @Query("SELECT COUNT(DISTINCT us.user.id) FROM UserSubscription us WHERE us.active = true AND us.plan.code <> :excludeCode AND us.createdAt BETWEEN :start AND :end")
    long countDistinctUserByActiveTrueAndPlanCodeNotBetween(String excludeCode, Instant start, Instant end);

    // Đếm active users cho từng plan code
    @Query("SELECT COUNT(us) FROM UserSubscription us WHERE us.plan.code = :code AND us.active = true")
    long countByPlanCodeAndActiveTrue(String code);

    // Đếm active users cho từng plan code trong khoảng
    @Query("SELECT COUNT(us) FROM UserSubscription us WHERE us.plan.code = :code AND us.active = true AND us.createdAt BETWEEN :start AND :end")
    long countByPlanCodeAndActiveTrueAndCreatedAtBetween(String code, Instant start, Instant end);

    // Tổng amountPaid theo plan trong khoảng thời gian
    @Query("SELECT COALESCE(SUM(us.amountPaid),0) FROM UserSubscription us WHERE us.plan.code = :code AND us.createdAt BETWEEN :start AND :end")
    BigDecimal sumAmountPaidByPlanAndCreatedAtBetween(String code, Instant start, Instant end);

    // Đếm active subscriptions trong khoảng
    long countByActiveTrueAndCreatedAtBetween(Instant start, Instant end);
}
