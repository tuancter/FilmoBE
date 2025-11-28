package com.groupx.film_server.repository;

import com.groupx.film_server.entity.Film;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FilmRepository extends JpaRepository<Film, UUID>, JpaSpecificationExecutor<Film> {
    Optional<Film> findBySlug(String slug);

    // Tổng lượt xem
    @Query("SELECT COALESCE(SUM(f.viewCount),0) FROM Film f")
    Long sumTotalViews();

    // Tổng lượt xem trong khoảng
    @Query("SELECT COALESCE(SUM(f.viewCount),0) FROM Film f WHERE f.createdAt BETWEEN :start AND :end")
    Long sumTotalViewsBetween(Instant start, Instant end);

    // Top viewed films (limit N)
    @Query("SELECT f FROM Film f ORDER BY f.viewCount DESC")
    List<Film> findTopByViewCount(Pageable pageable);

    default List<Film> findTopByViewCount(int limit) {
        return findTopByViewCount(org.springframework.data.domain.PageRequest.of(0, limit));
    }

    // Top liked films
    @Query("SELECT f FROM Film f ORDER BY f.likeCount DESC")
    List<Film> findTopByLikeCount(Pageable pageable);

    default List<Film> findTopByLikeCount(int limit) {
        return findTopByLikeCount(org.springframework.data.domain.PageRequest.of(0, limit));
    }

    // Top viewed films trong khoảng
    @Query("SELECT f FROM Film f WHERE f.createdAt BETWEEN :start AND :end ORDER BY f.viewCount DESC")
    List<Film> findTopByViewCountBetween(Instant start, Instant end, Pageable pageable);

    default List<Film> findTopByViewCountBetween(Instant start, Instant end, int limit) {
        return findTopByViewCountBetween(start, end, org.springframework.data.domain.PageRequest.of(0, limit));
    }

    // Top liked films trong khoảng
    @Query("SELECT f FROM Film f WHERE f.createdAt BETWEEN :start AND :end ORDER BY f.likeCount DESC")
    List<Film> findTopByLikeCountBetween(Instant start, Instant end, Pageable pageable);

    default List<Film> findTopByLikeCountBetween(Instant start, Instant end, int limit) {
        return findTopByLikeCountBetween(start, end, org.springframework.data.domain.PageRequest.of(0, limit));
    }

    // Views grouped by day
    @Query("SELECT FUNCTION('DATE', f.createdAt) AS d, COALESCE(SUM(f.viewCount),0) FROM Film f WHERE f.createdAt BETWEEN :start AND :end GROUP BY FUNCTION('DATE', f.createdAt) ORDER BY FUNCTION('DATE', f.createdAt)")
    List<Object[]> viewByDay(Instant start, Instant end);

    // Views grouped by month
    @Query("SELECT FUNCTION('DATE_FORMAT', f.createdAt, '%Y-%m') AS m, COALESCE(SUM(f.viewCount),0) FROM Film f WHERE f.createdAt BETWEEN :start AND :end GROUP BY m ORDER BY FUNCTION('DATE_FORMAT', f.createdAt, '%Y-%m')")
    List<Object[]> viewByMonth(Instant start, Instant end);

    // Views by topics: topic name, sum(viewCount) (all time)
    @Query("SELECT t.name, COALESCE(SUM(f.viewCount),0) FROM Film f JOIN f.topics t GROUP BY t.name ORDER BY COALESCE(SUM(f.viewCount),0) DESC")
    List<Object[]> viewByTopics();

    // Views by topics trong khoảng
    @Query("SELECT t.name, COALESCE(SUM(f.viewCount),0) FROM Film f JOIN f.topics t WHERE f.createdAt BETWEEN :start AND :end GROUP BY t.name ORDER BY COALESCE(SUM(f.viewCount),0) DESC")
    List<Object[]> viewByTopicsBetween(Instant start, Instant end);

    // Đếm phim tạo trong khoảng
    long countByCreatedAtBetween(Instant start, Instant end);
}
