package com.groupx.film_server.dto.response;

import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Response cho SubscriptionPlan
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubscriptionPlanResponse {
    private Long id;
    private String code;
    private String name;
    private String description;
    private BigDecimal pricePerMonth;
    private Boolean allowVip;
    private Integer maxQualityP;
    private Boolean defaultPlan;
    private Boolean trial;
    private Integer trialDays;
    private Boolean active;
    private Instant createdAt;
    private Instant updatedAt;
}
