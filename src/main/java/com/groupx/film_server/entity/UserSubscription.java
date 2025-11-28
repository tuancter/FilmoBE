package com.groupx.film_server.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "user_subscriptions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserSubscription {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(optional = false)
    @JoinColumn(name = "plan_id", nullable = false)
    private SubscriptionPlan plan;

    private Instant startAt;
    private Instant expireAt;

    private boolean autoRenew = false;
    private Integer renewPeriodMonths = 1;
    private boolean active = true;

    // số tiền đã thanh toán (phục vụ refund)
    private BigDecimal amountPaid = BigDecimal.ZERO;

    // mã tham chiếu thanh toán (txnRef từ VNPay)
    private String paymentReference;

    private Instant createdAt = Instant.now();
}
