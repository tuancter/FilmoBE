package com.groupx.film_server.service.helper;

import com.groupx.film_server.entity.UserSubscription;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;

/**
 * Helper tính toán số tiền hoàn lại dựa trên phần trăm thời gian đã sử dụng.
 * Công thức: refund = amountPaid × (1 - daysUsed / totalDays)
 * Nếu daysUsed / totalDays > threshold => không hoàn tiền.
 */
@Component
public class RefundCalculator {

    @Value("${refund.threshold.percent:10}")
    private int refundThresholdPercent;

    public BigDecimal calculateRefund(UserSubscription subscription) {
        Instant now = Instant.now();
        if (subscription.getStartAt() == null || subscription.getExpireAt() == null) return BigDecimal.ZERO;

        long totalDays = Duration.between(subscription.getStartAt(), subscription.getExpireAt()).toDays();
        long usedDays = Duration.between(subscription.getStartAt(), now).toDays();
        if (usedDays < 0) usedDays = 0;
        if (usedDays >= totalDays) return BigDecimal.ZERO;

        double usedPercent = (double) usedDays / (double) totalDays * 100.0;
        if (usedPercent >= refundThresholdPercent) return BigDecimal.ZERO;

        double remainRatio = 1.0 - (double) usedDays / (double) totalDays;
        return subscription.getAmountPaid().multiply(BigDecimal.valueOf(remainRatio));
    }
}
