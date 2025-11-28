package com.groupx.film_server.service.helper;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Helper tính toán chiết khấu theo số tháng đăng ký.
 * Ví dụ:
 * 1 tháng → 0%
 * 3 tháng → 10%
 * 6 tháng → 15%
 * 12 tháng → 20%
 */
@Component
public class DiscountCalculator {

    // Map định nghĩa phần trăm chiết khấu theo số tháng
    private static final Map<Integer, Integer> DISCOUNT_MAP = Map.of(
            1, 0,
            3, 10,
            6, 15,
            12, 20
    );

    /**
     * Tính số tiền sau chiết khấu
     * @param basePrice tổng giá gốc (pricePerMonth × months)
     * @param months số tháng đăng ký
     * @return giá sau khi áp dụng chiết khấu
     */
    public BigDecimal calculateDiscount(BigDecimal basePrice, int months) {
        int percent = DISCOUNT_MAP.getOrDefault(months, 0);
        if (percent <= 0) return basePrice;

        BigDecimal discountRatio = BigDecimal.valueOf(percent).divide(BigDecimal.valueOf(100));
        BigDecimal discountAmount = basePrice.multiply(discountRatio);
        return basePrice.subtract(discountAmount);
    }
}
