package com.groupx.film_server.service.impl;

import com.groupx.film_server.dto.request.TopupRequest;
import com.groupx.film_server.dto.response.PaymentRedirectResponse;
import com.groupx.film_server.dto.response.TransactionResponse;
import com.groupx.film_server.entity.*;
import com.groupx.film_server.enums.NotificationCategory;
import com.groupx.film_server.enums.TransactionStatus;
import com.groupx.film_server.enums.TransactionType;
import com.groupx.film_server.exception.AppException;
import com.groupx.film_server.repository.*;
import com.groupx.film_server.service.NotificationService;
import com.groupx.film_server.service.PaymentService;
import com.groupx.film_server.service.helper.DiscountCalculator;
import com.groupx.film_server.util.VnPayUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;

import jakarta.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * PaymentServiceImpl
 *
 * - createVnPayTopup: tạo Transaction (PENDING) + trả về URL VNPay
 * - createVnPaySubscriptionPayment: tạo Transaction (PENDING) cho mua gói + trả về URL VNPay
 * - handleVnPayIpn: xử lý callback IPN (idempotent) -> cập nhật Transaction, cập nhật User / tạo UserSubscription, gửi Notification
 * - handleVnPayReturn: chuyển tham số về frontend (chỉ dùng để hiển thị)
 *
 * Lưu ý:
 * - orderInfo được mã hóa/ràng buộc dạng:
 *    TOPUP: "TOPUP|<userId>|<amount>"
 *    SUB:   "SUB|<planId>|<months>|<userId>"
 *
 * - txnRef format: "TOPUP-<uuid>" hoặc "SUB-<uuid>"
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class PaymentServiceImpl implements PaymentService {

    private final VnPayUtil vnPayUtil;
    private final TransactionRepository transactionRepository;
    private final UserRepository userRepository;
    private final SubscriptionPlanRepository subscriptionPlanRepository;
    private final UserSubscriptionRepository userSubscriptionRepository;
    private final NotificationService notificationService;
    private final DiscountCalculator discountCalculator;

    // ========================= CREATE VNPay URL ========================= //

    @Override
    public PaymentRedirectResponse createVnPayTopup(TopupRequest request, UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy người dùng"));

        if (request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Số tiền nạp không hợp lệ");
        }

        String txnRef = "TOPUP-" + UUID.randomUUID().toString();
        String orderInfo = "TOPUP|" + user.getId().toString() + "|" + request.getAmount().toPlainString();

        // Tạo Transaction (PENDING)
        Transaction txn = Transaction.builder()
                .user(user)
                .type(TransactionType.TOPUP)
                .status(TransactionStatus.PENDING)
                .amount(request.getAmount())
                .beforeBalance(user.getBalance())
                .afterBalance(user.getBalance()) // cập nhật khi IPN success
                .vnPayTxnRef(txnRef)
                .vnPayOrderInfo(orderInfo)
                .createdAt(Instant.now())
                .build();
        transactionRepository.save(txn);

        String url = vnPayUtil.buildPaymentUrl(request.getAmount(), txnRef, orderInfo);
        return PaymentRedirectResponse.builder()
                .redirectUrl(url)
                .build();
    }

    @Override
    public PaymentRedirectResponse createVnPaySubscriptionPayment(UUID userId, Long planId, Integer months) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy người dùng"));

        SubscriptionPlan plan = subscriptionPlanRepository.findById(planId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy gói"));

        if (months == null || months <= 0) months = 1;
        BigDecimal baseAmount = plan.getPricePerMonth().multiply(BigDecimal.valueOf(months));
        BigDecimal amount = discountCalculator.calculateDiscount(baseAmount, months);

        String txnRef = "SUB-" + UUID.randomUUID().toString();
        String orderInfo = "SUB|" + plan.getId() + "|" + months + "|" + user.getId().toString();

        // Tạo Transaction (PENDING)
        Transaction txn = Transaction.builder()
                .user(user)
                .type(TransactionType.SUBSCRIPTION_PURCHASE)
                .status(TransactionStatus.PENDING)
                .amount(amount)
                .beforeBalance(user.getBalance())
                .afterBalance(user.getBalance()) // unchanged (payment via VNPay)
                .vnPayTxnRef(txnRef)
                .vnPayOrderInfo(orderInfo)
                .createdAt(Instant.now())
                .build();
        transactionRepository.save(txn);

        String url = vnPayUtil.buildPaymentUrl(amount, txnRef, orderInfo);
        return PaymentRedirectResponse.builder()
                .redirectUrl(url)
                .build();
    }

    // ========================= CALLBACK / IPN ========================= //

    @Override
    public void handleVnPayIpn(WebRequest webRequest) {
        // Convert WebRequest to HttpServletRequest to read parameters reliably
        if (!(webRequest instanceof ServletWebRequest)) {
            log.error("WebRequest is not instance of ServletWebRequest for IPN");
            throw new AppException(HttpStatus.BAD_REQUEST, "IPN request invalid");
        }
        HttpServletRequest req = ((ServletWebRequest) webRequest).getRequest();

        // Read all parameters into map
        Map<String, String> params = new TreeMap<>();
        Enumeration<String> names = req.getParameterNames();
        while (names.hasMoreElements()) {
            String name = names.nextElement();
            String value = req.getParameter(name);
            params.put(name, value);
        }

        log.info("VNPay IPN params: {}", params);

        // Validate signature
        boolean valid = vnPayUtil.validateSignature(new HashMap<>(params));
        if (!valid) {
            log.warn("VNPay IPN signature invalid");
            throw new AppException(HttpStatus.BAD_REQUEST, "Invalid signature");
        }

        String txnRef = params.get("vnp_TxnRef");
        String vnpCode = params.get("vnp_ResponseCode");
        String orderInfo = params.get("vnp_OrderInfo");
        String amountStr = params.get("vnp_Amount");

        if (txnRef == null) {
            log.error("VNPay IPN missing vnp_TxnRef");
            throw new AppException(HttpStatus.BAD_REQUEST, "Missing txn ref");
        }

        Transaction txn = transactionRepository.findByVnPayTxnRef(txnRef)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Giao dịch không tồn tại"));

        // Idempotency: nếu đã SUCCESS hoặc FAILED, ignore tiếp tục (but still return OK)
        if (txn.getStatus() == TransactionStatus.SUCCESS) {
            log.info("Transaction {} already SUCCESS - ignoring IPN", txnRef);
            return;
        }
        if (txn.getStatus() == TransactionStatus.FAILED && !"00".equals(vnpCode)) {
            log.info("Transaction {} already FAILED - ignoring IPN", txnRef);
            return;
        }

        // Update transaction basic fields
        txn.setVnPayResponseCode(vnpCode);
        txn.setVnPayOrderInfo(orderInfo);

        // VNPay trả amount với *100 (đơn vị nhỏ), convert về VND
        BigDecimal amount = BigDecimal.ZERO;
        try {
            if (amountStr != null) {
                amount = new BigDecimal(amountStr).divide(BigDecimal.valueOf(100));
            }
        } catch (Exception ex) {
            log.warn("Cannot parse vnp_Amount {}", amountStr, ex);
        }

        // VNPay success code = "00"
        boolean success = "00".equals(vnpCode);

        if (!success) {
            txn.setStatus(TransactionStatus.FAILED);
            transactionRepository.save(txn);
            // send notification about failure
            notificationService.create(
                    new com.groupx.film_server.dto.request.NotificationRequest(
                            txn.getUser().getId(),
                            NotificationCategory.PAYMENT,
                            "Thanh toán thất bại",
                            "Giao dịch " + txnRef + " không thành công. Mã trả về: " + vnpCode
                    )
            );
            return;
        }

        // Process SUCCESS: branch by type
        if (txn.getType() == TransactionType.TOPUP) {
            // Add to user balance
            User user = txn.getUser();
            BigDecimal before = user.getBalance() == null ? BigDecimal.ZERO : user.getBalance();
            BigDecimal addAmount = txn.getAmount() != null ? txn.getAmount() : amount;
            BigDecimal after = before.add(addAmount);

            user.setBalance(after);
            userRepository.save(user);

            txn.setStatus(TransactionStatus.SUCCESS);
            txn.setBeforeBalance(before);
            txn.setAfterBalance(after);
            transactionRepository.save(txn);

            // Notification
            notificationService.create(
                    new com.groupx.film_server.dto.request.NotificationRequest(
                            user.getId(),
                            NotificationCategory.PAYMENT,
                            "Nạp tiền thành công",
                            "Bạn đã nạp " + addAmount + " VNĐ vào ví."
                    )
            );

            return;
        } else if (txn.getType() == TransactionType.SUBSCRIPTION_PURCHASE) {
            // Parse orderInfo: "SUB|<planId>|<months>|<userId>"
            if (orderInfo == null || !orderInfo.startsWith("SUB|")) {
                log.error("Subscription orderInfo invalid: {}", orderInfo);
                throw new AppException(HttpStatus.BAD_REQUEST, "Invalid order info for subscription");
            }
            try {
                String[] parts = orderInfo.split("\\|");
                // parts[0] = "SUB"
                Long planId = Long.parseLong(parts[1]);
                int months = Integer.parseInt(parts[2]);
                UUID userIdFromOrder = UUID.fromString(parts[3]);

                // ensure txn.user matches or use userIdFromOrder
                User user = txn.getUser();
                if (!user.getId().equals(userIdFromOrder)) {
                    log.warn("Mismatch userId in txn vs orderInfo; using txn.user");
                }

                // Deactivate all current active subscriptions of this user
                List<UserSubscription> activeSubs = userSubscriptionRepository.findAllByActiveTrueAndUser(user);
                for (UserSubscription s : activeSubs) {
                    s.setActive(false);
                }
                userSubscriptionRepository.saveAll(activeSubs);

                SubscriptionPlan plan = subscriptionPlanRepository.findById(planId)
                        .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Plan not found"));

                // create UserSubscription
                Instant startAt = Instant.now();

                // Dùng LocalDateTime để cộng theo tháng
                LocalDateTime startLocal = LocalDateTime.now();
                LocalDateTime expireLocal = startLocal.plusMonths(months);

                // Chuyển về Instant (UTC) để lưu vào DB nếu cột là timestamp
                Instant expireAt = expireLocal.atZone(ZoneId.systemDefault()).toInstant();

                UserSubscription sub = UserSubscription.builder()
                        .user(user)
                        .plan(plan)
                        .startAt(startAt)
                        .expireAt(expireAt)
                        .amountPaid(txn.getAmount() != null ? txn.getAmount() : amount)
                        .paymentReference(txnRef)
                        .active(true)
                        .createdAt(Instant.now())
                        .build();
                userSubscriptionRepository.save(sub);

                // update user currentPlan
                user.setCurrentPlan(plan.getCode());
                userRepository.save(user);

                // update transaction
                txn.setStatus(TransactionStatus.SUCCESS);
                txn.setBeforeBalance(txn.getBeforeBalance()); // unchanged
                txn.setAfterBalance(txn.getAfterBalance());
                transactionRepository.save(txn);

                // notification
                notificationService.create(
                        new com.groupx.film_server.dto.request.NotificationRequest(
                                user.getId(),
                                NotificationCategory.SUBSCRIPTION,
                                "Mua gói thành công",
                                "Bạn đã mua gói " + plan.getName() + " trong " + months + " tháng."
                        )
                );
                return;
            } catch (Exception ex) {
                log.error("Error processing subscription IPN orderInfo {}", orderInfo, ex);
                // mark txn failed to be safe
                txn.setStatus(TransactionStatus.FAILED);
                transactionRepository.save(txn);
                throw new AppException(HttpStatus.INTERNAL_SERVER_ERROR, "Error processing subscription IPN");
            }
        } else {
            // Unknown transaction type — just mark success and log
            txn.setStatus(TransactionStatus.SUCCESS);
            transactionRepository.save(txn);
            log.warn("VNPay IPN processed unknown transaction type: {}", txn.getType());
            return;
        }
    }

    // ========================= RETURN HANDLER ========================= //

    @Override
    public TransactionResponse handleVnPayReturn(WebRequest webRequest) {
        if (!(webRequest instanceof ServletWebRequest)) {
            throw new IllegalArgumentException("Invalid return request");
        }

        HttpServletRequest req = ((ServletWebRequest) webRequest).getRequest();
        Map<String, String> params = new TreeMap<>();
        Enumeration<String> names = req.getParameterNames();
        while (names.hasMoreElements()) {
            String name = names.nextElement();
            params.put(name, req.getParameter(name));
        }

        // Validate signature
        boolean valid = vnPayUtil.validateSignature(new HashMap<>(params));
        if (!valid) {
            throw new IllegalArgumentException("Invalid signature");
        }

        String txnRef = params.get("vnp_TxnRef");
        String vnpCode = params.get("vnp_ResponseCode");

        if (txnRef == null) {
            throw new IllegalArgumentException("Missing transaction reference");
        }

        Optional<Transaction> opt = transactionRepository.findByVnPayTxnRef(txnRef);
        if (opt.isEmpty()) {
            throw new IllegalArgumentException("Transaction not found for reference: " + txnRef);
        }

        Transaction t = opt.get();

        // Build and return DTO
        return TransactionResponse.builder()
                .id(t.getId())
                .type(t.getType())
                .status(t.getStatus())
                .amount(t.getAmount())
                .beforeBalance(t.getBeforeBalance())
                .afterBalance(t.getAfterBalance())
                .vnPayTxnRef(t.getVnPayTxnRef())
                .vnPayResponseCode(vnpCode) // Cập nhật theo phản hồi từ VNPAY
                .vnPayOrderInfo(t.getVnPayOrderInfo())
                .createdAt(t.getCreatedAt())
                .build();
    }

}
