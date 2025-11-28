package com.groupx.film_server.dto.request;

import lombok.*;

import java.math.BigDecimal;

/**
 * DTO tạo / cập nhật SubscriptionPlan
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubscriptionPlanRequest {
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
}
