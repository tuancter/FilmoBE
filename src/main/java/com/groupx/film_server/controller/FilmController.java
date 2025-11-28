package com.groupx.film_server.controller;

import com.groupx.film_server.dto.request.FilmCreateRequest;
import com.groupx.film_server.dto.request.FilmUpdateRequest;
import com.groupx.film_server.dto.response.*;
import com.groupx.film_server.enums.AgeRestriction;
import com.groupx.film_server.service.FilmService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/films")
public class FilmController {

    private final FilmService filmService;

    public FilmController(FilmService filmService) {
        this.filmService = filmService;
    }

    // ======== CREATE ========
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<FilmResponse>> createFilm(
            @Valid @RequestBody FilmCreateRequest req,
            @RequestParam(required = false) String slug) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Thêm phim thành công",
                filmService.createFilm(req, slug)
        ));
    }

    // ======== UPDATE ========
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<FilmResponse>> updateFilm(
            @PathVariable UUID id,
            @RequestBody FilmUpdateRequest req) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Cập nhật phim thành công",
                filmService.updateFilm(id, req)
        ));
    }

    // ======== DELETE ========
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> deleteFilm(@PathVariable UUID id) {
        filmService.deleteFilm(id);
        return ResponseEntity.ok(ApiResponse.ok("Xóa phim thành công"));
    }

    // ======== GET BY ID ========
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<FilmResponse>> getFilmById(
            @PathVariable UUID id,
            @AuthenticationPrincipal UUID currentUserId) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Lấy thông tin phim thành công",
                filmService.getFilmById(id, currentUserId)
        ));
    }

    // ======== GET BY SLUG ========
    @GetMapping("/slug/{slug}")
    public ResponseEntity<ApiResponse<FilmResponse>> getFilmBySlug(
            @PathVariable String slug,
            @AuthenticationPrincipal UUID currentUserId) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Lấy thông tin phim theo slug thành công",
                filmService.getFilmBySlug(slug, currentUserId)
        ));
    }

    // ======== GET METADATA (fallback/debug) ========
    @GetMapping("/slug/{slug}/metadata")
    public ResponseEntity<ApiResponse<FilmMetadataResponse>> getMetadataBySlug(@PathVariable String slug) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Lấy metadata thành công",
                filmService.getMetadataBySlug(slug)
        ));
    }

    // ======== SEARCH ========
    @GetMapping
    public ResponseEntity<ApiResponse<PagedResponse<FilmResponse>>> searchFilms(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String topicIds,
            @RequestParam(required = false) String actorIds,
            @RequestParam(required = false) String countries,
            @RequestParam(required = false) String years,
            @RequestParam(required = false) AgeRestriction ageRestriction,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal UUID currentUserId) {

        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(ApiResponse.ok(
                "Tìm kiếm phim thành công",
                filmService.searchFilms(keyword, topicIds, actorIds, countries, years, ageRestriction, sortBy, direction, pageable, currentUserId)
        ));
    }

    // ======== VIEW LOGGING ========
    @PostMapping("/{id}/view")
    public ResponseEntity<ApiResponse<Void>> logView(@PathVariable UUID id,
                                                     @AuthenticationPrincipal UUID currentUserId,
                                                     @RequestParam(defaultValue = "0") long second,
                                                     HttpServletRequest request) {
        // --- Lấy IP thật ---
        String ip = extractClientIp(request);

        // --- Ghi log debug khi dev ---
        if (isDevEnvironment()) {
            System.out.printf("[logView] filmId=%s, userId=%s, ip=%s, second=%d%n",
                    id, currentUserId, ip, second);
        }

        // --- Gọi service ---
        filmService.logView(id, currentUserId, ip, second);
        return ResponseEntity.ok(ApiResponse.ok("Ghi nhận lượt xem thành công"));
    }

    /**
     * Helper lấy IP thật từ HttpServletRequest (ưu tiên X-Forwarded-For)
     */
    private String extractClientIp(HttpServletRequest request) {
        List<String> headerCandidates = List.of(
                "X-Forwarded-For",
                "X-Real-IP",
                "CF-Connecting-IP", // Cloudflare
                "True-Client-IP"
        );

        for (String header : headerCandidates) {
            String ipList = request.getHeader(header);
            if (ipList != null && !ipList.isBlank() && !"unknown".equalsIgnoreCase(ipList)) {
                return ipList.split(",")[0].trim();
            }
        }

        return request.getRemoteAddr() != null ? request.getRemoteAddr() : "unknown";
    }

    /**
     * Helper xác định môi trường dev/test để log thêm thông tin
     */
    private boolean isDevEnvironment() {
        String profile = System.getProperty("spring.profiles.active");
        if (profile == null || profile.isBlank()) {
            profile = System.getenv("SPRING_PROFILES_ACTIVE");
        }
        return profile == null || profile.matches("(?i)(dev|local|test)");
    }


    // ======== FAVORITES ========
    @PostMapping("/{id}/favorite")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Boolean>> toggleFavorite(@PathVariable UUID id,
                                                               @AuthenticationPrincipal UUID currentUserId) {
        boolean isLiked = filmService.toggleFavorite(id, currentUserId);
        return ResponseEntity.ok(ApiResponse.ok("Cập nhật trạng thái yêu thích thành công", isLiked));
    }

    @GetMapping("/favorites")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PagedResponse<FavoriteFilmResponse>>> getMyFavorites(
            @AuthenticationPrincipal UUID currentUserId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction) {
        Sort.Direction dir = "asc".equalsIgnoreCase(direction) ? Sort.Direction.ASC : Sort.Direction.DESC;
        Pageable pageable = PageRequest.of(page, size, Sort.by(dir, sortBy));
        return ResponseEntity.ok(ApiResponse.ok(
                "Lấy danh sách phim yêu thích thành công",
                filmService.getFavorites(currentUserId, pageable)
        ));
    }

    // ======== WATCH PROGRESS ========
    @GetMapping("/{id}/progress")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<FilmProgressResponse>> getProgress(
            @PathVariable UUID id,
            @AuthenticationPrincipal UUID currentUserId) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Lấy tiến độ xem thành công",
                filmService.getProgress(id, currentUserId)
        ));
    }

    // ======== HISTORY ========
    @GetMapping("/history")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PagedResponse<WatchedFilmResponse>>> getHistory(
            @AuthenticationPrincipal UUID currentUserId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "updatedAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction) {
        Sort.Direction dir = "asc".equalsIgnoreCase(direction) ? Sort.Direction.ASC : Sort.Direction.DESC;
        Pageable pageable = PageRequest.of(page, size, Sort.by(dir, sortBy));
        return ResponseEntity.ok(ApiResponse.ok(
                "Lấy danh sách phim đã xem thành công",
                filmService.getHistory(currentUserId, pageable)
        ));
    }
}
