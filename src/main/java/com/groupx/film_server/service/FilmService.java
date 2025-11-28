package com.groupx.film_server.service;

import com.groupx.film_server.dto.request.FilmCreateRequest;
import com.groupx.film_server.dto.request.FilmUpdateRequest;
import com.groupx.film_server.dto.response.*;
import com.groupx.film_server.enums.AgeRestriction;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface FilmService {

    // ======== CRUD ========
    FilmResponse createFilm(FilmCreateRequest req, String slug); // hỗ trợ upload-first (slug có thể null)
    FilmResponse updateFilm(UUID filmId, FilmUpdateRequest req);
    void deleteFilm(UUID filmId);

    // ======== GET ========
    FilmResponse getFilmById(UUID filmId, UUID currentUserId);
    FilmResponse getFilmBySlug(String slug, UUID currentUserId);
    FilmMetadataResponse getMetadataBySlug(String slug);

    // ======== SEARCH ========
    PagedResponse<FilmResponse> searchFilms(String keyword,
                                            String topicIds,
                                            String actorIds,
                                            String countries,
                                            String years,
                                            AgeRestriction ageRestriction,
                                            String sortBy,
                                            String direction,
                                            Pageable pageable,
                                            UUID currentUserId);

    // ======== VIEW & HISTORY ========
    void logView(UUID filmId, UUID userId, String ip, long second);
    FilmProgressResponse getProgress(UUID filmId, UUID userId);
    PagedResponse<WatchedFilmResponse> getHistory(UUID userId, Pageable pageable);

    // ======== FAVORITE ========
    boolean toggleFavorite(UUID filmId, UUID userId);
    PagedResponse<FavoriteFilmResponse> getFavorites(UUID userId, Pageable pageable);
}
