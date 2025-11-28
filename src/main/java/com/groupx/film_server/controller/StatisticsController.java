package com.groupx.film_server.controller;

import com.groupx.film_server.dto.response.DashboardResponse;
import com.groupx.film_server.dto.response.ApiResponse;
import com.groupx.film_server.service.StatisticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * Controller thống kê (statistics).
 */
@RestController
@RequestMapping("/api/statistics")
@RequiredArgsConstructor
public class StatisticsController {

    private final StatisticsService statisticsService;

    /**
     * Lấy dashboard / thống kê hệ thống.
     *
     * @param startDate yyyy-MM-dd (nullable)
     * @param endDate   yyyy-MM-dd (nullable)
     * @param period    "day" hoặc "month" (nullable -> default "day")
     * @param fillZero  true/false, mặc định true (fill 0 cho các ngày/tháng không có dữ liệu)
     * @param maxRange  giới hạn số ngày hoặc tháng (tùy period), mặc định 30
     */
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<DashboardResponse>> getStatistics(
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(required = false) String period,
            @RequestParam(required = false, defaultValue = "true") boolean fillZero,
            @RequestParam(required = false, defaultValue = "30") int maxRange
    ) {
        DashboardResponse res = statisticsService.getStatistics(startDate, endDate, period, fillZero, maxRange);
        return ResponseEntity.ok(ApiResponse.ok("Lấy thống kê thành công", res));
    }
}
