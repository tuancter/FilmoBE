package com.groupx.film_server.entity;

import com.groupx.film_server.enums.TransactionStatus;
import com.groupx.film_server.enums.TransactionType;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "transactions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Transaction {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Cho phép user = null để khi xóa user vẫn giữ transaction
    @ManyToOne
    @JoinColumn(name = "user_id", foreignKey = @ForeignKey(name = "fk_transaction_user"))
    private User user;

    @Enumerated(EnumType.STRING)
    private TransactionType type;

    @Enumerated(EnumType.STRING)
    private TransactionStatus status = TransactionStatus.PENDING;

    private BigDecimal amount;
    private BigDecimal beforeBalance;
    private BigDecimal afterBalance;

    // thông tin VNPay để tra soát
    private String vnPayTxnRef;
    private String vnPayResponseCode;
    private String vnPayOrderInfo;

    private Instant createdAt = Instant.now();
}
