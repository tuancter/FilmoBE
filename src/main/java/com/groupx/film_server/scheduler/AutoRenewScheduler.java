package com.groupx.film_server.scheduler;

import com.groupx.film_server.dto.response.AutoRenewResultResponse;
import com.groupx.film_server.service.AutoRenewService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Scheduler for AutoRenew and ExpireReminder jobs.
 *
 * Cron values are configurable via application.properties:
 * - autorenew.cron (default: "0 0 1 * * *") -> 01:00 daily
 * - autorenew.reminder.cron (default: "0 30 1 * * *") -> 01:30 daily
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AutoRenewScheduler {

    private final AutoRenewService autoRenewService;

    // chạy auto renew theo cron (đọc từ application.properties)
    @Scheduled(cron = "${autorenew.cron:0 0 1 * * *}")
    public void runAutoRenew() {
        log.info("AutoRenewScheduler - starting auto renew job");
        AutoRenewResultResponse res = autoRenewService.runAutoRenewJob();
        log.info("AutoRenewScheduler - finished: checked={}, renewed={}, failed={}",
                res.getTotalChecked(), res.getRenewed(), res.getFailed());
    }

    // chạy reminder job (nhắc trước expire)
    @Scheduled(cron = "${autorenew.reminder.cron:0 30 1 * * *}")
    public void runReminder() {
        log.info("AutoRenewScheduler - starting expire reminder job");
        AutoRenewResultResponse res = autoRenewService.runExpireReminderJob();
        log.info("AutoRenewScheduler - remindersSent={}", res.getRemindersSent());
    }
}
