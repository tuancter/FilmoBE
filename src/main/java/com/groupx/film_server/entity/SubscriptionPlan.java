package com.groupx.film_server.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "subscription_plans")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubscriptionPlan {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String code; // ví dụ: FREE, STANDARD, ULTRA

    private String name;
    private String description;

    private BigDecimal pricePerMonth;
    private boolean allowVip;
    private Integer maxQualityP;

    private boolean defaultPlan = false; // gói mặc định khi tạo tài khoản
    private boolean trial = false;       // gói thử
    private Integer trialDays;           // số ngày thử nếu trial = true

    private boolean active = true;

    private Instant createdAt = Instant.now();
    private Instant updatedAt = Instant.now();
}
