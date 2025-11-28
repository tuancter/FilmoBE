package com.groupx.film_server.service.impl;

import com.groupx.film_server.dto.request.NotificationRequest;
import com.groupx.film_server.dto.response.AutoRenewResultResponse;
import com.groupx.film_server.entity.SubscriptionPlan;
import com.groupx.film_server.entity.Transaction;
import com.groupx.film_server.entity.User;
import com.groupx.film_server.entity.UserSubscription;
import com.groupx.film_server.enums.NotificationCategory;
import com.groupx.film_server.enums.TransactionStatus;
import com.groupx.film_server.enums.TransactionType;
import com.groupx.film_server.exception.AppException;
import com.groupx.film_server.repository.SubscriptionPlanRepository;
import com.groupx.film_server.repository.TransactionRepository;
import com.groupx.film_server.repository.UserRepository;
import com.groupx.film_server.repository.UserSubscriptionRepository;
import com.groupx.film_server.service.AutoRenewService;
import com.groupx.film_server.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Implement logic Auto-Renew và Expire Reminder.
 *
 * - Đọc cấu hình:
 *    + autorenew.window.days (mặc định 1) : kiểm tra các subscription expire <= now + window
 *    + autorenew.reminder.days (mặc định "3,1") : danh sách ngày gửi nhắc trước expire
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AutoRenewServiceImpl implements AutoRenewService {

    private final UserSubscriptionRepository userSubscriptionRepository;
    private final UserRepository userRepository;
    private final TransactionRepository transactionRepository;
    private final SubscriptionPlanRepository subscriptionPlanRepository;
    private final NotificationService notificationService;

    // số ngày window để kiểm tra auto-renew (ví dụ: 1 day)
    @Value("${autorenew.window.days:1}")
    private int autorenewWindowDays;

    // danh sách ngày để gửi reminder (CSV) ví dụ "3,1"
    @Value("${autorenew.reminder.days:3,1}")
    private String reminderDaysCsv;

    @Override
    @Transactional
    public AutoRenewResultResponse runAutoRenewJob() {
        Instant now = Instant.now();
        Instant threshold = now.plus(autorenewWindowDays, ChronoUnit.DAYS);

        List<UserSubscription> candidates = userSubscriptionRepository.findAllByActiveTrueAndExpireAtBefore(threshold);

        int total = 0;
        int renewed = 0;
        int failed = 0;

        for (UserSubscription sub : candidates) {
            total++;
            try {
                if (!sub.isActive()) {
                    continue;
                }
                if (!sub.isAutoRenew()) {
                    // not set to auto renew, skip (reminder job will handle notifications)
                    continue;
                }

                User user = sub.getUser();
                SubscriptionPlan plan = sub.getPlan();
                int months = (sub.getRenewPeriodMonths() != null && sub.getRenewPeriodMonths() > 0)
                        ? sub.getRenewPeriodMonths() : 1;

                BigDecimal price = plan.getPricePerMonth() == null ? BigDecimal.ZERO
                        : plan.getPricePerMonth().multiply(BigDecimal.valueOf(months));

                BigDecimal userBalance = user.getBalance() == null ? BigDecimal.ZERO : user.getBalance();

                if (userBalance.compareTo(price) >= 0) {
                    // đủ tiền -> trừ và gia hạn
                    BigDecimal before = userBalance;
                    BigDecimal after = before.subtract(price);
                    user.setBalance(after);
                    user.setCurrentPlan(plan.getCode());
                    userRepository.save(user);

                    // extend subscription
                    Instant newStart = Instant.now();
                    Instant newExpire = newStart.plus(months, ChronoUnit.MONTHS);
                    sub.setStartAt(newStart);
                    sub.setExpireAt(newExpire);
                    sub.setAmountPaid(price);
                    sub.setPaymentReference("AUTO-" + UUID.randomUUID());
                    sub.setActive(true);
                    userSubscriptionRepository.save(sub);

                    // tạo transaction success
                    transactionRepository.save(Transaction.builder()
                            .user(user)
                            .type(TransactionType.SUBSCRIPTION_PURCHASE)
                            .status(TransactionStatus.SUCCESS)
                            .amount(price)
                            .beforeBalance(before)
                            .afterBalance(after)
                            .vnPayOrderInfo("AUTO_RENEW|" + sub.getId())
                            .createdAt(Instant.now())
                            .build());

                    // notification success
                    notificationService.create(new NotificationRequest(
                            user.getId(),
                            NotificationCategory.SUBSCRIPTION,
                            "Gia hạn tự động thành công",
                            "Gói " + plan.getName() + " đã được gia hạn tự động trong " + months + " tháng."
                    ));

                    renewed++;
                } else {
                    // không đủ tiền -> revert FREE, set inactive
                    sub.setActive(false);
                    userSubscriptionRepository.save(sub);

                    user.setCurrentPlan("FREE");
                    userRepository.save(user);

                    // notification failed
                    notificationService.create(new NotificationRequest(
                            user.getId(),
                            NotificationCategory.SUBSCRIPTION,
                            "Gia hạn tự động thất bại",
                            "Không đủ tiền trong ví để gia hạn gói " + sub.getPlan().getName() + ". Gói đã chuyển về FREE."
                    ));

                    failed++;
                }
            } catch (Exception ex) {
                log.error("Error auto-renew subscription id={} userId={}", sub.getId(),
                        sub.getUser() != null ? sub.getUser().getId() : null, ex);
                failed++;
            }
        }

        return AutoRenewResultResponse.builder()
                .totalChecked(total)
                .renewed(renewed)
                .failed(failed)
                .remindersSent(0)
                .build();
    }

    @Override
    @Transactional
    public AutoRenewResultResponse runExpireReminderJob() {
        Instant now = Instant.now();

        List<Integer> days = parseReminderDays(reminderDaysCsv);
        int remindersSent = 0;
        int totalChecked = 0;

        for (int d : days) {
            Instant threshold = now.plus(d, ChronoUnit.DAYS);
            // lấy các subscription expireAt vào hoặc trước threshold nhưng vẫn active
            List<UserSubscription> subs = userSubscriptionRepository.findAllByActiveTrueAndExpireAtBefore(threshold);
            // filter those that actually expire within the exact day window (to avoid duplicates across different d)
            List<UserSubscription> subsToNotify = subs.stream()
                    .filter(s -> {
                        long daysUntil = ChronoUnit.DAYS.between(now.truncatedTo(ChronoUnit.DAYS), s.getExpireAt().truncatedTo(ChronoUnit.DAYS));
                        return daysUntil == d;
                    })
                    .collect(Collectors.toList());

            for (UserSubscription sub : subsToNotify) {
                try {
                    notificationService.create(new NotificationRequest(
                            sub.getUser().getId(),
                            NotificationCategory.SUBSCRIPTION,
                            "Thông báo: gói sắp hết hạn",
                            "Gói " + sub.getPlan().getName() + " sẽ hết hạn sau " + d + " ngày."
                    ));
                    remindersSent++;
                    totalChecked++;
                } catch (Exception ex) {
                    log.error("Error sending expire reminder for subscription id={}", sub.getId(), ex);
                }
            }
        }

        return AutoRenewResultResponse.builder()
                .totalChecked(totalChecked)
                .renewed(0)
                .failed(0)
                .remindersSent(remindersSent)
                .build();
    }

    // ============== helpers ============== //

    private List<Integer> parseReminderDays(String csv) {
        if (csv == null || csv.isBlank()) return List.of(3, 1);
        try {
            return Arrays.stream(csv.split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .map(Integer::parseInt)
                    .sorted(Comparator.reverseOrder()) // process larger days first to avoid overlap
                    .collect(Collectors.toList());
        } catch (Exception ex) {
            log.warn("Invalid autorenew.reminder.days value: {}. Using default 3,1", csv);
            return List.of(3, 1);
        }
    }
}
