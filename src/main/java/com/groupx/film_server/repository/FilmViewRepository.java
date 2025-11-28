package com.groupx.film_server.repository;

import com.groupx.film_server.entity.FilmView;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FilmViewRepository extends JpaRepository<FilmView, UUID> {
    Optional<FilmView> findFirstByFilmIdAndUserIdOrderByUpdatedAtDesc(UUID filmId, UUID userId);
    Optional<FilmView> findFirstByFilmIdAndIpAddressOrderByUpdatedAtDesc(UUID filmId, String ip);

    List<FilmView> findByUserId(UUID userId);

    void deleteAllByUserId(UUID userId);
    void deleteAllByFilmId(UUID filmId);
}
