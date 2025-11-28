package com.groupx.film_server.service;

import com.groupx.film_server.dto.response.AutoRenewResultResponse;

/**
 * Service cho Auto-Renew job và Expire Reminder job.
 *
 * NOTE: interface - implement trong AutoRenewServiceImpl.
 */
public interface AutoRenewService {

    /**
     * Chạy job auto-renew:
     * - Tìm các UserSubscription.active = true và expireAt <= now + 1 day
     * - Nếu autoRenew = true và balance >= price -> trừ tiền, gia hạn, tạo Transaction, gửi notification
     * - Nếu autoRenew = true nhưng không đủ tiền -> revert FREE, set active=false, gửi notification lỗi
     *
     * @return kết quả tóm tắt (số lượng đã kiểm tra, gia hạn thành công, thất bại)
     */
    AutoRenewResultResponse runAutoRenewJob();

    /**
     * Gửi reminder cho các subscription sắp hết hạn theo cấu hình (những ngày trước expireAt).
     *
     * @return kết quả tóm tắt (số reminders đã gửi)
     */
    AutoRenewResultResponse runExpireReminderJob();
}
