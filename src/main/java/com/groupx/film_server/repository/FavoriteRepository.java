package com.groupx.film_server.repository;

import com.groupx.film_server.entity.Favorite;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FavoriteRepository extends JpaRepository<Favorite, UUID> {
    Optional<Favorite> findByFilmIdAndUserId(UUID filmId, UUID userId);
    Page<Favorite> findByUserId(UUID userId, Pageable pageable);
    List<Favorite> findByUserId(UUID userId);
    boolean existsByFilmIdAndUserId(UUID filmId, UUID userId);

    void deleteAllByUserId(UUID userId);
    void deleteAllByFilmId(UUID filmId);
}
