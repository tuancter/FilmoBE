package com.groupx.film_server.service;

import com.groupx.film_server.dto.response.DashboardResponse;

/**
 * Service cung cấp dữ liệu thống kê / dashboard.
 */
public interface StatisticsService {

    /**
     * Lấy dashboard thống kê trong khoảng thời gian.
     *
     * @param startDate bắt đầu theo định dạng yyyy-MM-dd (nullable -> mặc định từ epoch)
     * @param endDate   kết thúc theo định dạng yyyy-MM-dd (nullable -> mặc định now)
     * @param period    "day" hoặc "month" (nullable -> default "day")
     * @param fillZero  có tự động fill 0 vào các mốc thời gian không có dữ liệu (nullable -> default true)
     * @param maxRange  giới hạn số ngày hoặc tháng được phép tính (nullable -> default 30)
     * @return DashboardResponse chứa toàn bộ số liệu cần thiết cho dashboard
     */
    DashboardResponse getStatistics(String startDate,
                                    String endDate,
                                    String period,
                                    boolean fillZero,
                                    int maxRange);
}
