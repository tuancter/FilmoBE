package com.groupx.film_server.service;

import com.groupx.film_server.dto.request.TopupRequest;
import com.groupx.film_server.dto.response.PaymentRedirectResponse;
import com.groupx.film_server.dto.response.TransactionResponse;
import org.springframework.web.context.request.WebRequest;

import java.util.Map;
import java.util.UUID;

/**
 * Service xử lý thanh toán qua VNPay & nạp tiền
 * NOTE: đây chỉ là interface khung, logic thực hiện trong PaymentServiceImpl (phase 5)
 */
public interface PaymentService {

    /**
     * Tạo yêu cầu nạp tiền, trả về link VNPay
     */
    PaymentRedirectResponse createVnPayTopup(TopupRequest request, UUID userId);

    /**
     * Tạo link VNPay cho thanh toán gói Subscription
     * (được gọi nội bộ từ SubscriptionService)
     */
    PaymentRedirectResponse createVnPaySubscriptionPayment(UUID userId, Long planId, Integer months);

    /**
     * Xử lý callback IPN từ VNPay
     * @param request toàn bộ tham số VNPay gửi về (vnp_*)
     */
    void handleVnPayIpn(WebRequest request);

    /**
     * Xử lý redirect trả về frontend (vnp_ReturnUrl)
     * Chỉ trả về dữ liệu để frontend hiển thị kết quả (SUCCESS/FAILED)
     */
    TransactionResponse handleVnPayReturn(WebRequest request);
}
