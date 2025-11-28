package com.groupx.film_server.dto.response;

import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Response cho UserSubscription (hiển thị cho user)
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubscriptionResponse {
    private Long id;
    private Long planId;
    private String planCode;
    private String planName;
    private Instant startAt;
    private Instant expireAt;
    private Boolean autoRenew;
    private Integer renewPeriodMonths;
    private Boolean active;
    private BigDecimal amountPaid;
    private String paymentReference;
    private Instant createdAt;
}
