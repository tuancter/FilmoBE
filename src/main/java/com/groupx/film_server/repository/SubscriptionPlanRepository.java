package com.groupx.film_server.repository;

import com.groupx.film_server.entity.SubscriptionPlan;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.Optional;

public interface SubscriptionPlanRepository extends JpaRepository<SubscriptionPlan, Long>, JpaSpecificationExecutor<SubscriptionPlan> {
    Optional<SubscriptionPlan> findByCodeAndActiveTrue(String code);
    Optional<SubscriptionPlan> findByDefaultPlanTrue();
    Page<SubscriptionPlan> findAllByActiveTrue(Pageable pageable);
    List<SubscriptionPlan> findAllByActiveTrue();
}
