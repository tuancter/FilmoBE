package com.groupx.film_server.dto.request;

import lombok.*;

import java.util.UUID;

/**
 * DTO cho yêu cầu mua / gia hạn gói
 * - planId: id của gói
 * - months: số tháng mua (1,3,12,...)
 * - useWallet: nếu true sẽ trừ balance, nếu không có link VNPay trả về
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PurchaseRequest {
    private Long planId;
    private Integer months = 1;
    private Boolean useWallet = false;
}
