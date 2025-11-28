package com.groupx.film_server.controller;

import com.groupx.film_server.dto.request.TopupRequest;
import com.groupx.film_server.dto.response.ApiResponse;
import com.groupx.film_server.dto.response.PaymentRedirectResponse;
import com.groupx.film_server.dto.response.TransactionResponse;
import com.groupx.film_server.service.PaymentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.request.WebRequest;

import java.util.Map;
import java.util.UUID;

/**
 * Controller xử lý thanh toán qua VNPay
 * Bao gồm:
 * - Tạo yêu cầu nạp tiền
 * - IPN callback
 * - Return redirect từ VNPay
 */
@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    /**
     * API: user tạo yêu cầu nạp tiền
     */
    @PostMapping("/topup")
    @PreAuthorize("hasRole('USER')")
    public ResponseEntity<ApiResponse<PaymentRedirectResponse>> createTopup(
            @RequestBody TopupRequest request,
            @AuthenticationPrincipal UUID userId
    ) {
        PaymentRedirectResponse response = paymentService.createVnPayTopup(request, userId);
        return ResponseEntity.ok(ApiResponse.ok("Tạo yêu cầu nạp tiền thành công", response));
    }

    /**
     * API: user mua gói trực tiếp qua VNPay (bỏ qua ví)
     */
    @PostMapping("/vnpay/create")
    @PreAuthorize("hasRole('USER')")
    public ResponseEntity<ApiResponse<PaymentRedirectResponse>> createSubscriptionPayment(
            @RequestParam Long planId,
            @RequestParam(required = false, defaultValue = "1") Integer months,
            @AuthenticationPrincipal UUID userId
    ) {
        PaymentRedirectResponse response = paymentService.createVnPaySubscriptionPayment(userId, planId, months);
        return ResponseEntity.ok(ApiResponse.ok("Tạo yêu cầu thanh toán gói thành công", response));
    }


    /**
     * VNPay gọi IPN callback (backend)
     * VNPay sẽ gửi POST đến endpoint này để xác thực giao dịch
     */
    @PostMapping("/vnpay/ipn")
    public ResponseEntity<String> handleVnPayIpn(WebRequest request) {
        paymentService.handleVnPayIpn(request);
        // VNPay yêu cầu trả chuỗi “OK” để xác nhận callback hợp lệ
        return ResponseEntity.ok("OK");
    }

    /**
     * Người dùng được redirect về frontend sau khi thanh toán (returnUrl)
     */
    @GetMapping("/vnpay/return")
    public ResponseEntity<ApiResponse<TransactionResponse>> handleVnPayReturn(WebRequest request) {
        // Tạm hard code vì VnPay k call Ipn
        paymentService.handleVnPayIpn(request);

        TransactionResponse result = paymentService.handleVnPayReturn(request);
        return ResponseEntity.ok(ApiResponse.ok("Kết quả thanh toán", result));
    }
}
