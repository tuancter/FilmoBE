package com.groupx.film_server.service.impl;

import com.groupx.film_server.dto.response.DashboardResponse;
import com.groupx.film_server.entity.SubscriptionPlan;
import com.groupx.film_server.exception.AppException;
import com.groupx.film_server.repository.*;
import com.groupx.film_server.service.StatisticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Triển khai logic thống kê, trả dữ liệu dạng time-series (theo ngày hoặc tháng).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StatisticsServiceImpl implements StatisticsService {

    private final UserRepository userRepository;
    private final FilmRepository filmRepository;
    private final TransactionRepository transactionRepository;
    private final UserSubscriptionRepository userSubscriptionRepository;
    private final SubscriptionPlanRepository subscriptionPlanRepository;

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(ZoneOffset.UTC);
    private static final DateTimeFormatter MONTH_FMT = DateTimeFormatter.ofPattern("yyyy-MM").withZone(ZoneOffset.UTC);

    @Override
    public DashboardResponse getStatistics(String startDate, String endDate, String period, boolean fillZero, int maxRange) {
        String p = (period == null || period.isBlank()) ? "day" : period.toLowerCase();
        // parse dates
        Instant start = (startDate == null || startDate.isBlank())
                ? Instant.EPOCH
                : LocalDate.parse(startDate).atStartOfDay().toInstant(ZoneOffset.UTC);
        Instant end = (endDate == null || endDate.isBlank())
                ? Instant.now()
                : LocalDate.parse(endDate).atTime(23,59,59).toInstant(ZoneOffset.UTC);

        // validate range based on period and maxRange
        validateRange(start, end, p, maxRange);

        // General stats (Áp dụng khoảng thời gian start..end khi thích hợp)
        long totalUsers = userRepository.countByCreatedAtBetween(start, end);
        // totalActiveUsers: nếu user muốn "active trong khoảng" thì đếm lastLogin nằm trong khoảng
        long totalActiveUsers = userRepository.countByLastLoginBetween(start, end);

        long totalFilms = filmRepository.countByCreatedAtBetween(start, end);
        long totalTransactions = transactionRepository.countByCreatedAtBetween(start, end);

        BigDecimal totalRevenue = transactionRepository.sumRevenueBetween(start, end) == null ? BigDecimal.ZERO : transactionRepository.sumRevenueBetween(start, end);

        // totalSubscriptions: số subscription active trong khoảng (createdAt between)
        long totalSubscriptions = userSubscriptionRepository.countByActiveTrueAndCreatedAtBetween(start, end);

        // totalSubscribers: distinct users who have active subscriptions excluding FREE, trong khoảng
        long totalSubscribers = userSubscriptionRepository.countDistinctUserByActiveTrueAndPlanCodeNotBetween("FREE", start, end);

        Long totalViewsLong = filmRepository.sumTotalViewsBetween(start, end);
        long totalViews = totalViewsLong == null ? 0L : totalViewsLong;

        BigDecimal avgRevenuePerUser = BigDecimal.ZERO;
        if (totalUsers > 0) {
            avgRevenuePerUser = totalRevenue.divide(BigDecimal.valueOf(totalUsers), 2, RoundingMode.HALF_UP);
        }
        double averageWatchPerUser = totalUsers > 0 ? ((double) totalViews) / totalUsers : 0.0;

        // Time series
        List<DashboardResponse.RevenuePoint> revenuePoints = buildRevenueSeries(start, end, p, fillZero);
        List<DashboardResponse.UserGrowthPoint> userGrowth = buildUserGrowthSeries(start, end, p, fillZero);
        List<DashboardResponse.ViewPoint> viewSeries = buildViewSeries(start, end, p, fillZero);

        // Plan breakdown
        List<SubscriptionPlan> plans = subscriptionPlanRepository.findAllByActiveTrue();
        List<DashboardResponse.PlanStats> planStats = new ArrayList<>();
        for (SubscriptionPlan plan : plans) {
            long activeUsersForPlan = userSubscriptionRepository.countByPlanCodeAndActiveTrueAndCreatedAtBetween(plan.getCode(), start, end);
            BigDecimal revenueForPlan = userSubscriptionRepository.sumAmountPaidByPlanAndCreatedAtBetween(plan.getCode(), start, end);
            if (revenueForPlan == null) revenueForPlan = BigDecimal.ZERO;
            DashboardResponse.PlanStats ps = new DashboardResponse.PlanStats();
            ps.setCode(plan.getCode());
            ps.setName(plan.getName());
            ps.setActiveUsers(activeUsersForPlan);
            ps.setRevenue(revenueForPlan);
            planStats.add(ps);
        }

        // Top films (lọc theo khoảng thời gian)
        List<DashboardResponse.TopFilm> topViewed = filmRepository.findTopByViewCountBetween(start, end, 5).stream().map(f -> {
            DashboardResponse.TopFilm t = new DashboardResponse.TopFilm();
            t.setTitle(f.getTitle());
            t.setCount(f.getViewCount());
            return t;
        }).toList();

        List<DashboardResponse.TopFilm> topLiked = filmRepository.findTopByLikeCountBetween(start, end, 5).stream().map(f -> {
            DashboardResponse.TopFilm t = new DashboardResponse.TopFilm();
            t.setTitle(f.getTitle());
            t.setCount(f.getLikeCount());
            return t;
        }).toList();

        // Views by topics (lọc theo khoảng thời gian)
        List<DashboardResponse.TopicStats> topicStats = new ArrayList<>();
        List<Object[]> topics = filmRepository.viewByTopicsBetween(start, end);
        for (Object[] row : topics) {
            String topicName = (String) row[0];
            Number total = (Number) row[1];
            DashboardResponse.TopicStats ts = new DashboardResponse.TopicStats();
            ts.setTopicName(topicName);
            ts.setTotalViews(total == null ? 0L : total.longValue());
            topicStats.add(ts);
        }

        // Build response
        DashboardResponse resp = new DashboardResponse();
        DashboardResponse.Metadata metadata = new DashboardResponse.Metadata();
        metadata.setStartDate(startDate);
        metadata.setEndDate(endDate);
        metadata.setPeriod(p);
        metadata.setFillZero(fillZero);
        metadata.setMaxRange(maxRange);
        resp.setMetadata(metadata);

        DashboardResponse.GeneralStats g = new DashboardResponse.GeneralStats();
        g.setTotalUsers(totalUsers);
        g.setTotalActiveUsers(totalActiveUsers);
        g.setTotalSubscribers(totalSubscribers);
        g.setTotalFilms(totalFilms);
        g.setTotalTransactions(totalTransactions);
        g.setTotalRevenue(totalRevenue);
        g.setAvgRevenuePerUser(avgRevenuePerUser);
        g.setTotalSubscriptions(totalSubscriptions);
        g.setAverageWatchPerUser(Math.round(averageWatchPerUser * 100.0) / 100.0);
        g.setTotalViews(totalViews);

        resp.setGeneral(g);
        resp.setRevenueByPeriod(revenuePoints);
        resp.setNewUsersByPeriod(userGrowth);
        resp.setViewByPeriod(viewSeries);
        resp.setPlanBreakdown(planStats);
        resp.setTopViewedFilms(topViewed);
        resp.setTopLikedFilms(topLiked);
        resp.setViewsByTopics(topicStats);

        return resp;
    }

    // ================= helpers for series ================= //

    private void validateRange(Instant start, Instant end, String period, int maxRange) {
        LocalDate s = start.atZone(ZoneOffset.UTC).toLocalDate();
        LocalDate e = end.atZone(ZoneOffset.UTC).toLocalDate();

        long diff;
        if ("month".equals(period)) {
            LocalDate sMonth = s.withDayOfMonth(1);
            LocalDate eMonth = e.withDayOfMonth(1);
            diff = ChronoUnit.MONTHS.between(sMonth, eMonth) + 1;
        } else {
            diff = ChronoUnit.DAYS.between(s, e) + 1;
        }

        if (diff > maxRange) {
            throw new AppException(HttpStatus.BAD_REQUEST,
                    "Khoảng thời gian vượt quá giới hạn cho phép: " + maxRange + " " + ("month".equals(period) ? "months" : "days"));
        }
    }

    private List<DashboardResponse.RevenuePoint> buildRevenueSeries(Instant start, Instant end, String period, boolean fillZero) {
        List<DashboardResponse.RevenuePoint> list = new ArrayList<>();
        if ("month".equals(period)) {
            List<Object[]> rows = transactionRepository.revenueByMonth(start, end);
            // convert rows to map month->amount
            Map<String, BigDecimal> map = new HashMap<>();
            for (Object[] r : rows) {
                String month = (String) r[0];
                Number amt = (Number) r[1];
                BigDecimal value = amt == null ? BigDecimal.ZERO : new BigDecimal(amt.toString());
                map.put(month, value);
            }
            if (fillZero) {
                Map<String, BigDecimal> filled = fillZeroMonthsForRevenue(start, end, map);
                for (Map.Entry<String, BigDecimal> e : filled.entrySet()) {
                    DashboardResponse.RevenuePoint p = new DashboardResponse.RevenuePoint();
                    p.setDate(e.getKey());
                    p.setAmount(e.getValue());
                    list.add(p);
                }
            } else {
                // keep as returned (preserve DB order if any)
                for (Map.Entry<String, BigDecimal> e : map.entrySet()) {
                    DashboardResponse.RevenuePoint p = new DashboardResponse.RevenuePoint();
                    p.setDate(e.getKey());
                    p.setAmount(e.getValue());
                    list.add(p);
                }
            }
        } else {
            List<Object[]> rows = transactionRepository.revenueByDay(start, end);
            Map<String, BigDecimal> map = new HashMap<>();
            for (Object[] r : rows) {
                java.sql.Date d = (java.sql.Date) r[0];
                LocalDate localDate = d.toLocalDate();
                Number amt = (Number) r[1];
                BigDecimal value = amt == null ? BigDecimal.ZERO : new BigDecimal(amt.toString());
                map.put(localDate.format(DATE_FMT), value);
            }
            if (fillZero) {
                Map<String, BigDecimal> filled = fillZeroDaysForRevenue(start, end, map);
                for (Map.Entry<String, BigDecimal> e : filled.entrySet()) {
                    DashboardResponse.RevenuePoint p = new DashboardResponse.RevenuePoint();
                    p.setDate(e.getKey());
                    p.setAmount(e.getValue());
                    list.add(p);
                }
            } else {
                for (Map.Entry<String, BigDecimal> e : map.entrySet()) {
                    DashboardResponse.RevenuePoint p = new DashboardResponse.RevenuePoint();
                    p.setDate(e.getKey());
                    p.setAmount(e.getValue());
                    list.add(p);
                }
            }
        }
        return list;
    }

    private List<DashboardResponse.UserGrowthPoint> buildUserGrowthSeries(Instant start, Instant end, String period, boolean fillZero) {
        List<DashboardResponse.UserGrowthPoint> list = new ArrayList<>();
        if ("month".equals(period)) {
            List<Object[]> rows = userRepository.newUsersByMonth(start, end);
            Map<String, Long> map = new HashMap<>();
            for (Object[] r : rows) {
                String month = (String) r[0];
                Number cnt = (Number) r[1];
                map.put(month, cnt == null ? 0L : cnt.longValue());
            }
            if (fillZero) {
                Map<String, Long> filled = fillZeroMonthsForCounts(start, end, map);
                for (Map.Entry<String, Long> e : filled.entrySet()) {
                    DashboardResponse.UserGrowthPoint p = new DashboardResponse.UserGrowthPoint();
                    p.setDate(e.getKey());
                    p.setCount(e.getValue());
                    list.add(p);
                }
            } else {
                for (Map.Entry<String, Long> e : map.entrySet()) {
                    DashboardResponse.UserGrowthPoint p = new DashboardResponse.UserGrowthPoint();
                    p.setDate(e.getKey());
                    p.setCount(e.getValue());
                    list.add(p);
                }
            }
        } else {
            List<Object[]> rows = userRepository.newUsersByDay(start, end);
            Map<String, Long> map = new HashMap<>();
            for (Object[] r : rows) {
                java.sql.Date d = (java.sql.Date) r[0];
                LocalDate localDate = d.toLocalDate();
                Number cnt = (Number) r[1];
                map.put(localDate.format(DATE_FMT), cnt == null ? 0L : cnt.longValue());
            }
            if (fillZero) {
                Map<String, Long> filled = fillZeroDaysForCounts(start, end, map);
                for (Map.Entry<String, Long> e : filled.entrySet()) {
                    DashboardResponse.UserGrowthPoint p = new DashboardResponse.UserGrowthPoint();
                    p.setDate(e.getKey());
                    p.setCount(e.getValue());
                    list.add(p);
                }
            } else {
                for (Map.Entry<String, Long> e : map.entrySet()) {
                    DashboardResponse.UserGrowthPoint p = new DashboardResponse.UserGrowthPoint();
                    p.setDate(e.getKey());
                    p.setCount(e.getValue());
                    list.add(p);
                }
            }
        }
        return list;
    }

    private List<DashboardResponse.ViewPoint> buildViewSeries(Instant start, Instant end, String period, boolean fillZero) {
        List<DashboardResponse.ViewPoint> list = new ArrayList<>();
        if ("month".equals(period)) {
            List<Object[]> rows = filmRepository.viewByMonth(start, end);
            Map<String, Long> map = new HashMap<>();
            for (Object[] r : rows) {
                String month = (String) r[0];
                Number cnt = (Number) r[1];
                map.put(month, cnt == null ? 0L : cnt.longValue());
            }
            if (fillZero) {
                Map<String, Long> filled = fillZeroMonthsForCounts(start, end, map);
                for (Map.Entry<String, Long> e : filled.entrySet()) {
                    DashboardResponse.ViewPoint p = new DashboardResponse.ViewPoint();
                    p.setDate(e.getKey());
                    p.setCount(e.getValue());
                    list.add(p);
                }
            } else {
                for (Map.Entry<String, Long> e : map.entrySet()) {
                    DashboardResponse.ViewPoint p = new DashboardResponse.ViewPoint();
                    p.setDate(e.getKey());
                    p.setCount(e.getValue());
                    list.add(p);
                }
            }
        } else {
            List<Object[]> rows = filmRepository.viewByDay(start, end);
            Map<String, Long> map = new HashMap<>();
            for (Object[] r : rows) {
                java.sql.Date d = (java.sql.Date) r[0];
                LocalDate localDate = d.toLocalDate();
                Number cnt = (Number) r[1];
                map.put(localDate.format(DATE_FMT), cnt == null ? 0L : cnt.longValue());
            }
            if (fillZero) {
                Map<String, Long> filled = fillZeroDaysForCounts(start, end, map);
                for (Map.Entry<String, Long> e : filled.entrySet()) {
                    DashboardResponse.ViewPoint p = new DashboardResponse.ViewPoint();
                    p.setDate(e.getKey());
                    p.setCount(e.getValue());
                    list.add(p);
                }
            } else {
                for (Map.Entry<String, Long> e : map.entrySet()) {
                    DashboardResponse.ViewPoint p = new DashboardResponse.ViewPoint();
                    p.setDate(e.getKey());
                    p.setCount(e.getValue());
                    list.add(p);
                }
            }
        }
        return list;
    }

    // ============ fill helpers ============

    private Map<String, BigDecimal> fillZeroDaysForRevenue(Instant start, Instant end, Map<String, BigDecimal> raw) {
        Map<String, BigDecimal> result = new LinkedHashMap<>();
        LocalDate s = start.atZone(ZoneOffset.UTC).toLocalDate();
        LocalDate e = end.atZone(ZoneOffset.UTC).toLocalDate();
        while (!s.isAfter(e)) {
            String key = s.format(DATE_FMT);
            result.put(key, raw.getOrDefault(key, BigDecimal.ZERO));
            s = s.plusDays(1);
        }
        return result;
    }

    private Map<String, BigDecimal> fillZeroMonthsForRevenue(Instant start, Instant end, Map<String, BigDecimal> raw) {
        Map<String, BigDecimal> result = new LinkedHashMap<>();
        LocalDate s = start.atZone(ZoneOffset.UTC).toLocalDate().withDayOfMonth(1);
        LocalDate e = end.atZone(ZoneOffset.UTC).toLocalDate().withDayOfMonth(1);
        while (!s.isAfter(e)) {
            String key = s.format(MONTH_FMT);
            result.put(key, raw.getOrDefault(key, BigDecimal.ZERO));
            s = s.plusMonths(1);
        }
        return result;
    }

    private Map<String, Long> fillZeroDaysForCounts(Instant start, Instant end, Map<String, Long> raw) {
        Map<String, Long> result = new LinkedHashMap<>();
        LocalDate s = start.atZone(ZoneOffset.UTC).toLocalDate();
        LocalDate e = end.atZone(ZoneOffset.UTC).toLocalDate();
        while (!s.isAfter(e)) {
            String key = s.format(DATE_FMT);
            result.put(key, raw.getOrDefault(key, 0L));
            s = s.plusDays(1);
        }
        return result;
    }

    private Map<String, Long> fillZeroMonthsForCounts(Instant start, Instant end, Map<String, Long> raw) {
        Map<String, Long> result = new LinkedHashMap<>();
        LocalDate s = start.atZone(ZoneOffset.UTC).toLocalDate().withDayOfMonth(1);
        LocalDate e = end.atZone(ZoneOffset.UTC).toLocalDate().withDayOfMonth(1);
        while (!s.isAfter(e)) {
            String key = s.format(MONTH_FMT);
            result.put(key, raw.getOrDefault(key, 0L));
            s = s.plusMonths(1);
        }
        return result;
    }

}
