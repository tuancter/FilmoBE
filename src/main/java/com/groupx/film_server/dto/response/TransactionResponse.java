package com.groupx.film_server.dto.response;

import com.groupx.film_server.enums.TransactionStatus;
import com.groupx.film_server.enums.TransactionType;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * DTO trả về khi lấy danh sách hoặc chi tiết giao dịch
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TransactionResponse {
    private Long id;
    private TransactionType type;
    private TransactionStatus status;
    private BigDecimal amount;
    private BigDecimal beforeBalance;
    private BigDecimal afterBalance;
    private String vnPayTxnRef;
    private String vnPayResponseCode;
    private String vnPayOrderInfo;
    private Instant createdAt;
}
