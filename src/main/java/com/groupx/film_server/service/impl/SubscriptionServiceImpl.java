package com.groupx.film_server.service.impl;

import com.groupx.film_server.dto.request.*;
import com.groupx.film_server.dto.response.PagedResponse;
import com.groupx.film_server.dto.response.PaymentRedirectResponse;
import com.groupx.film_server.dto.response.SubscriptionPlanResponse;
import com.groupx.film_server.dto.response.SubscriptionResponse;
import com.groupx.film_server.entity.*;
import com.groupx.film_server.enums.NotificationCategory;
import com.groupx.film_server.enums.TransactionStatus;
import com.groupx.film_server.enums.TransactionType;
import com.groupx.film_server.exception.AppException;
import com.groupx.film_server.mapper.SubscriptionMapper;
import com.groupx.film_server.mapper.SubscriptionPlanMapper;
import com.groupx.film_server.repository.*;
import com.groupx.film_server.service.NotificationService;
import com.groupx.film_server.service.SubscriptionService;
import com.groupx.film_server.service.helper.DiscountCalculator;
import com.groupx.film_server.service.helper.RefundCalculator;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Triển khai logic chính cho module Subscription.
 * Bao gồm:
 *  - CRUD gói (admin)
 *  - Mua/gia hạn
 *  - Refund
 *  - Auto renew flag
 */
@Service
@RequiredArgsConstructor
@Transactional
public class SubscriptionServiceImpl implements SubscriptionService {

    private final SubscriptionPlanRepository planRepository;
    private final UserSubscriptionRepository userSubscriptionRepository;
    private final UserRepository userRepository;
    private final TransactionRepository transactionRepository;
    private final NotificationService notificationService;
    private final RefundCalculator refundCalculator;
    private final DiscountCalculator discountCalculator;
    private final SubscriptionPlanMapper planMapper;
    private final SubscriptionMapper subscriptionMapper;
    private final SubscriptionPlanRepository subscriptionPlanRepository;

    // ========================= ADMIN ============================= //

    /**
     * Admin: tạo gói subscription mới
     */
    @Override
    public SubscriptionPlanResponse createPlan(SubscriptionPlanRequest request, UUID adminId) {
        if (planRepository.findByCodeAndActiveTrue(request.getCode()).isPresent()) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Mã gói đã tồn tại");
        }
        SubscriptionPlan plan = SubscriptionPlan.builder()
                .code(request.getCode())
                .name(request.getName())
                .description(request.getDescription())
                .pricePerMonth(request.getPricePerMonth())
                .allowVip(request.getAllowVip())
                .maxQualityP(request.getMaxQualityP())
                .defaultPlan(request.getDefaultPlan())
                .trial(request.getTrial())
                .trialDays(request.getTrialDays())
                .active(true)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();
        planRepository.save(plan);
        return planMapper.toResponse(plan);
    }

    /**
     * Admin: cập nhật gói subscription
     */
    @Override
    public SubscriptionPlanResponse updatePlan(Long planId, SubscriptionPlanRequest request, UUID adminId) {
        SubscriptionPlan plan = planRepository.findById(planId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy gói"));

        if (request.getName() != null) plan.setName(request.getName());
        if (request.getDescription() != null) plan.setDescription(request.getDescription());
        if (request.getPricePerMonth() != null) plan.setPricePerMonth(request.getPricePerMonth());
        if (request.getMaxQualityP() != null) plan.setMaxQualityP(request.getMaxQualityP());
        if (request.getAllowVip() != null) plan.setAllowVip(request.getAllowVip());
        if (request.getTrial() != null) plan.setTrial(request.getTrial());
        if (request.getTrialDays() != null) plan.setTrialDays(request.getTrialDays());
        plan.setUpdatedAt(Instant.now());

        planRepository.save(plan);
        return planMapper.toResponse(plan);
    }

    /**
     * Admin: xóa hoặc deactivate gói
     * - Deactivate gói
     * - Refund user nếu đủ điều kiện
     * - Push notification tới user
     */
    @Override
    public void deletePlan(Long planId, UUID adminId) {
        SubscriptionPlan plan = planRepository.findById(planId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy gói"));

        plan.setActive(false);
        planRepository.save(plan);

        List<UserSubscription> activeSubs = userSubscriptionRepository.findAllByPlanAndActiveTrue(plan);
        for (UserSubscription sub : activeSubs) {
            BigDecimal refundAmount = refundCalculator.calculateRefund(sub);
            if (refundAmount.compareTo(BigDecimal.ZERO) > 0) {
                User user = sub.getUser();
                user.setBalance(user.getBalance().add(refundAmount));
                user.setCurrentPlan("FREE");
                userRepository.save(user);

                sub.setActive(false);
                userSubscriptionRepository.save(sub);

                transactionRepository.save(Transaction.builder()
                        .user(user)
                        .type(TransactionType.REFUND)
                        .status(TransactionStatus.SUCCESS)
                        .amount(refundAmount)
                        .beforeBalance(user.getBalance().subtract(refundAmount))
                        .afterBalance(user.getBalance())
                        .createdAt(Instant.now())
                        .build());

                // Gửi thông báo
                notificationService.create(
                        new NotificationRequest(
                                user.getId(),
                                NotificationCategory.SUBSCRIPTION,
                                "Gói " + plan.getName() + " bị ngừng cung cấp",
                                "Bạn đã được hoàn tiền " + refundAmount + " VNĐ do gói bị dừng cung cấp."
                        )
                );
            } else {
                // Không đủ điều kiện hoàn
                sub.setActive(false);
                userSubscriptionRepository.save(sub);
                sub.getUser().setCurrentPlan("FREE");
                userRepository.save(sub.getUser());

                notificationService.create(
                        new NotificationRequest(
                                sub.getUser().getId(),
                                NotificationCategory.SUBSCRIPTION,
                                "Gói " + plan.getName() + " bị ngừng cung cấp",
                                "Gói của bạn đã bị dừng, không đủ điều kiện hoàn tiền theo chính sách."
                        )
                );
            }
        }
    }

    // ========================= PUBLIC ============================= //

    /**
     * Lấy danh sách gói đang hoạt động (paging, sort)
     */
    @Override
    public PagedResponse<SubscriptionPlanResponse> getPlans(String keyword, Pageable pageable) {
        Specification<SubscriptionPlan> spec = (root, query, cb) -> cb.isTrue(root.get("active"));

        if (keyword != null && !keyword.isBlank()) {
            String likePattern = "%" + keyword.toLowerCase() + "%";
            spec = spec.and((root, query, cb) ->
                    cb.like(cb.lower(root.get("name")), likePattern)
            );
        }

        Page<SubscriptionPlan> page = planRepository.findAll(spec, pageable);

        PagedResponse<SubscriptionPlanResponse> res = new PagedResponse<>();
        res.setContent(page.map(planMapper::toResponse).getContent());
        res.setTotalElements(page.getTotalElements());
        res.setTotalPages(page.getTotalPages());
        res.setPage(page.getNumber());
        res.setSize(page.getSize());
        res.setLast(page.isLast());
        return res;
    }


    /**
     * Lấy gói hiện tại của user
     */
    @Override
    public SubscriptionResponse getMySubscription(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy người dùng"));
        UserSubscription sub = userSubscriptionRepository.findTopByUserAndActiveTrueOrderByExpireAtDesc(user)
                .orElse(null);
        return subscriptionMapper.toResponse(sub);
    }

    /**
     * User: mua hoặc gia hạn gói
     * Nếu useWallet = true → trừ tiền trong ví
     * Nếu useWallet = false → trả về redirect URL của VNPay
     */
    @Override
    public Object purchase(PurchaseRequest request, UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy người dùng"));
        SubscriptionPlan plan = planRepository.findById(request.getPlanId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy gói"));

        BigDecimal baseAmount = plan.getPricePerMonth().multiply(BigDecimal.valueOf(request.getMonths()));
        BigDecimal amount = discountCalculator.calculateDiscount(baseAmount, request.getMonths());

        // Nếu dùng ví
        if (Boolean.TRUE.equals(request.getUseWallet())) {
            if (user.getBalance().compareTo(amount) < 0)
                throw new AppException(HttpStatus.BAD_REQUEST, "Số dư không đủ để thanh toán");

            user.setBalance(user.getBalance().subtract(amount));
            user.setCurrentPlan(plan.getCode());
            userRepository.save(user);

            // Deactivate all current active subscriptions of this user
            List<UserSubscription> activeSubs = userSubscriptionRepository.findAllByActiveTrueAndUser(user);
            for (UserSubscription s : activeSubs) {
                s.setActive(false);
            }
            userSubscriptionRepository.saveAll(activeSubs);

            Instant startAt = Instant.now();

            // Dùng LocalDateTime để cộng theo tháng
            LocalDateTime startLocal = LocalDateTime.now();
            LocalDateTime expireLocal = startLocal.plusMonths(request.getMonths());

            // Chuyển về Instant (UTC) để lưu vào DB nếu cột là timestamp
            // Thêm logic nếu là FREE -> không giới hạn tg (bên VnPay k cần vì k gd dưới 5k đc)
            Instant expireAt = plan.getCode().equals("FREE") ? null : expireLocal.atZone(ZoneId.systemDefault()).toInstant();

            UserSubscription subscription = UserSubscription.builder()
                    .user(user)
                    .plan(plan)
                    .startAt(startAt)
                    .expireAt(expireAt)
                    .amountPaid(amount)
                    .active(true)
                    .createdAt(startAt)
                    .build();
            userSubscriptionRepository.save(subscription);

            transactionRepository.save(Transaction.builder()
                    .user(user)
                    .type(TransactionType.SUBSCRIPTION_PURCHASE)
                    .status(TransactionStatus.SUCCESS)
                    .amount(amount)
                    .beforeBalance(user.getBalance().add(amount))
                    .afterBalance(user.getBalance())
                    .createdAt(Instant.now())
                    .build());

            notificationService.create(
                    new NotificationRequest(
                            user.getId(),
                            NotificationCategory.SUBSCRIPTION,
                            "Mua gói thành công",
                            "Bạn đã đăng ký gói " + plan.getName() + " trong " + request.getMonths() + " tháng."
                    )
            );

            return subscriptionMapper.toResponse(subscription);
        }

        // Nếu không dùng ví => chuyển hướng sang VNPay (sẽ xử lý tại PaymentService)
        return PaymentRedirectResponse.builder()
                .redirectUrl("/api/payments/vnpay/create?planId=" + plan.getId())
                .message("Vui lòng hoàn tất thanh toán qua VNPay")
                .build();
    }

    /**
     * User: bật/tắt auto renew
     */
    @Override
    public void setAutoRenew(AutoRenewRequest request, UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy người dùng"));
        UserSubscription sub = userSubscriptionRepository.findTopByUserAndActiveTrueOrderByExpireAtDesc(user)
                .orElseThrow(() -> new AppException(HttpStatus.BAD_REQUEST, "Người dùng chưa có gói đang hoạt động"));

        sub.setAutoRenew(request.getAutoRenew());
        userSubscriptionRepository.save(sub);
    }

    /**
     * User: yêu cầu hoàn tiền (theo threshold)
     */
    @Override
    public void requestRefund(RefundRequest request, UUID userId) {
        UserSubscription sub = userSubscriptionRepository.findById(request.getSubscriptionId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy đăng ký"));

        if (!sub.getUser().getId().equals(userId))
            throw new AppException(HttpStatus.FORBIDDEN, "Không thể hoàn tiền đăng ký của người khác");
        if (!sub.isActive())
            throw new AppException(HttpStatus.BAD_REQUEST, "Gói này không còn hoạt động");

        BigDecimal refundAmount = refundCalculator.calculateRefund(sub);
        if (refundAmount.compareTo(BigDecimal.ZERO) <= 0)
            throw new AppException(HttpStatus.BAD_REQUEST, "Không đủ điều kiện hoàn tiền");

        User user = sub.getUser();
        user.setBalance(user.getBalance().add(refundAmount));
        user.setCurrentPlan("FREE");
        userRepository.save(user);

        sub.setActive(false);
        userSubscriptionRepository.save(sub);

        subscriptionPlanRepository.findByCodeAndActiveTrue("FREE").ifPresent(plan -> {
            UserSubscription freeSub = UserSubscription.builder()
                    .user(user)
                    .plan(plan)
                    .startAt(Instant.now())
                    .expireAt(null)
                    .autoRenew(false)
                    .active(true)
                    .amountPaid(BigDecimal.ZERO)
                    .createdAt(Instant.now())
                    .build();
            userSubscriptionRepository.save(freeSub);
        });

        transactionRepository.save(Transaction.builder()
                .user(user)
                .type(TransactionType.REFUND)
                .status(TransactionStatus.SUCCESS)
                .amount(refundAmount)
                .beforeBalance(user.getBalance().subtract(refundAmount))
                .afterBalance(user.getBalance())
                .createdAt(Instant.now())
                .build());

        notificationService.create(
                new NotificationRequest(
                        userId,
                        NotificationCategory.SUBSCRIPTION,
                        "Hoàn tiền thành công",
                        "Bạn đã được hoàn " + refundAmount + " VNĐ cho gói " + sub.getPlan().getName()
                )
        );
    }
}
