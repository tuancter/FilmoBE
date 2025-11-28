package com.groupx.film_server.dto.response;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * DTO hợp nhất dùng cho dashboard thống kê.
 */
@Data
public class DashboardResponse {

    private Metadata metadata;

    private GeneralStats general;
    private List<RevenuePoint> revenueByPeriod;
    private List<UserGrowthPoint> newUsersByPeriod;
    private List<ViewPoint> viewByPeriod;
    private List<PlanStats> planBreakdown;
    private List<TopFilm> topViewedFilms;
    private List<TopFilm> topLikedFilms;
    private List<TopicStats> viewsByTopics;

    @Data
    public static class Metadata {
        private String startDate;
        private String endDate;
        private String period;
        private boolean fillZero;
        private int maxRange;
    }

    @Data
    public static class GeneralStats {
        private long totalUsers;
        private long totalActiveUsers;
        private long totalSubscribers;      // loại trừ FREE
        private long totalFilms;
        private long totalTransactions;
        private BigDecimal totalRevenue;
        private BigDecimal avgRevenuePerUser;
        private long totalSubscriptions;    // userSubscriptions active
        private double averageWatchPerUser;
        private long totalViews;
    }

    @Data
    public static class RevenuePoint {
        private String date;
        private BigDecimal amount;
    }

    @Data
    public static class UserGrowthPoint {
        private String date;
        private long count;
    }

    @Data
    public static class ViewPoint {
        private String date;
        private long count;
    }

    @Data
    public static class PlanStats {
        private String code;
        private String name;
        private long activeUsers;
        private BigDecimal revenue;
    }

    @Data
    public static class TopFilm {
        private String title;
        private long count;
    }

    @Data
    public static class TopicStats {
        private String topicName;
        private long totalViews;
    }
}
