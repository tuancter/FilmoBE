package com.groupx.film_server.controller;

import com.groupx.film_server.dto.request.AutoRenewRequest;
import com.groupx.film_server.dto.request.PurchaseRequest;
import com.groupx.film_server.dto.request.RefundRequest;
import com.groupx.film_server.dto.request.SubscriptionPlanRequest;
import com.groupx.film_server.dto.response.PagedResponse;
import com.groupx.film_server.dto.response.SubscriptionPlanResponse;
import com.groupx.film_server.dto.response.SubscriptionResponse;
import com.groupx.film_server.service.SubscriptionService;
import com.groupx.film_server.dto.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * Controller quản lý Subscription (gói, mua/gia hạn, refund, auto-renew)
 *
 * Lưu ý:
 * - Phân quyền admin dùng @PreAuthorize
 * - userId lấy từ @AuthenticationPrincipal (project đang dùng)
 * - Các request ít param có thể dùng @RequestParam (đã áp dụng ở GET list)
 */
@RestController
@RequestMapping("/api/subscriptions")
@RequiredArgsConstructor
public class SubscriptionController {

    private final SubscriptionService subscriptionService;

    // ADMIN: tạo gói
    @PostMapping("/plans")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<SubscriptionPlanResponse>> createPlan(
            @RequestBody SubscriptionPlanRequest request,
            @AuthenticationPrincipal UUID adminId
    ) {
        SubscriptionPlanResponse res = subscriptionService.createPlan(request, adminId);
        return ResponseEntity.ok(new ApiResponse<>(true, "Tạo gói thành công", res));
    }

    // ADMIN: update gói
    @PutMapping("/plans/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<SubscriptionPlanResponse>> updatePlan(
            @PathVariable Long id,
            @RequestBody SubscriptionPlanRequest request,
            @AuthenticationPrincipal UUID adminId
    ) {
        SubscriptionPlanResponse res = subscriptionService.updatePlan(id, request, adminId);
        return ResponseEntity.ok(new ApiResponse<>(true, "Cập nhật gói thành công", res));
    }

    // ADMIN: delete/deactivate plan (kèm refund logic trong ServiceImpl)
    @DeleteMapping("/plans/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<String>> deletePlan(
            @PathVariable Long id,
            @AuthenticationPrincipal UUID adminId
    ) {
        subscriptionService.deletePlan(id, adminId);
        return ResponseEntity.ok(new ApiResponse<>(true, "Xóa/Deactive gói thành công", null));
    }

    // Public: lấy danh sách gói
    @GetMapping("/plans")
    public ResponseEntity<ApiResponse<PagedResponse<SubscriptionPlanResponse>>> getPlans(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction
    ) {
        Sort.Direction dir = "asc".equalsIgnoreCase(direction) ? Sort.Direction.ASC : Sort.Direction.DESC;
        Pageable pageable = PageRequest.of(page, size, Sort.by(dir, sortBy));

        return ResponseEntity.ok(ApiResponse.ok(
                "Lấy danh sách gói thành công",
                subscriptionService.getPlans(keyword, pageable)
        ));
    }

    // User: lấy gói hiện tại
    @GetMapping("/my")
    public ResponseEntity<ApiResponse<SubscriptionResponse>> getMySubscription(
            @AuthenticationPrincipal UUID userId
    ) {
        SubscriptionResponse res = subscriptionService.getMySubscription(userId);
        return ResponseEntity.ok(new ApiResponse<>(true, "Lấy gói hiện tại thành công", res));
    }

    // User: mua / gia hạn gói
    @PostMapping("/purchase")
    public ResponseEntity<ApiResponse<Object>> purchase(
            @RequestBody PurchaseRequest request,
            @AuthenticationPrincipal UUID userId
    ) {
        Object result = subscriptionService.purchase(request, userId);
        return ResponseEntity.ok(new ApiResponse<>(true, "Yêu cầu mua/gia hạn đã được xử lý", result));
    }

    // User: bật/tắt auto renew
    @PostMapping("/auto-renew")
    public ResponseEntity<ApiResponse<String>> setAutoRenew(
            @RequestBody AutoRenewRequest request,
            @AuthenticationPrincipal UUID userId
    ) {
        subscriptionService.setAutoRenew(request, userId);
        return ResponseEntity.ok(new ApiResponse<>(true, "Cập nhật auto-renew thành công", null));
    }

    // User: yêu cầu refund
    @PostMapping("/refund")
    public ResponseEntity<ApiResponse<String>> refund(
            @RequestBody RefundRequest request,
            @AuthenticationPrincipal UUID userId
    ) {
        subscriptionService.requestRefund(request, userId);
        return ResponseEntity.ok(new ApiResponse<>(true, "Yêu cầu hoàn tiền đã được ghi nhận", null));
    }
}
