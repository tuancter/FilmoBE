package com.groupx.film_server.dto.request;

import lombok.*;

import java.math.BigDecimal;

/**
 * DTO dùng khi user yêu cầu nạp tiền qua VNPay
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TopupRequest {
    private BigDecimal amount;  // số tiền nạp
}
