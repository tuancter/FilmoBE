package com.groupx.film_server.service;

import com.groupx.film_server.dto.request.AutoRenewRequest;
import com.groupx.film_server.dto.request.PurchaseRequest;
import com.groupx.film_server.dto.request.RefundRequest;
import com.groupx.film_server.dto.request.SubscriptionPlanRequest;
import com.groupx.film_server.dto.response.PagedResponse;
import com.groupx.film_server.dto.response.SubscriptionPlanResponse;
import com.groupx.film_server.dto.response.SubscriptionResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

/**
 * Service interface chứa các API chính của module Subscription.
 *
 * NOTE: đây là interface (khung). Logic thực hiện trong SubscriptionServiceImpl (phase 5).
 */
public interface SubscriptionService {

    // Admin: tạo gói
    SubscriptionPlanResponse createPlan(SubscriptionPlanRequest request, UUID adminId);

    // Admin: update gói
    SubscriptionPlanResponse updatePlan(Long planId, SubscriptionPlanRequest request, UUID adminId);

    // Admin: deactivate / delete gói (kèm refund logic xử lý phía ServiceImpl)
    void deletePlan(Long planId, UUID adminId);

    // Public: lấy danh sách gói (filter, keyword, sort, paging)
    PagedResponse<SubscriptionPlanResponse> getPlans(String keyword, Pageable pageable);

    // User: lấy gói hiện tại của user
    SubscriptionResponse getMySubscription(UUID userId);

    // User: mua / gia hạn (nếu useWallet true, service impl sẽ xử lý trừ balance; nếu false trả về URL VNPay)
    Object purchase(PurchaseRequest request, UUID userId); // trả về SubscriptionResponse hoặc PaymentRedirectResponse (interface-level generic)

    // User: bật/tắt auto renew
    void setAutoRenew(AutoRenewRequest request, UUID userId);

    // User: yêu cầu refund
    void requestRefund(RefundRequest request, UUID userId);
}
