package com.groupx.film_server.repository;

import com.groupx.film_server.entity.FilmProgress;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface FilmProgressRepository extends JpaRepository<FilmProgress, UUID> {
    Optional<FilmProgress> findByFilmIdAndUserId(UUID filmId, UUID userId);
    Page<FilmProgress> findByUserId(UUID userId, Pageable pageable);

    void deleteAllByUserId(UUID userId);
    void deleteAllByFilmId(UUID filmId);
}
