package com.groupx.film_server.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.groupx.film_server.dto.request.FilmCreateRequest;
import com.groupx.film_server.dto.request.FilmUpdateRequest;
import com.groupx.film_server.dto.response.*;
import com.groupx.film_server.entity.*;
import com.groupx.film_server.enums.AgeRestriction;
import com.groupx.film_server.exception.AppException;
import com.groupx.film_server.mapper.FilmMapper;
import com.groupx.film_server.repository.*;
import com.groupx.film_server.service.FilmService;
import com.groupx.film_server.util.specifications.FilmSpecifications;
import com.groupx.film_server.util.file.FileMetadataUtils;
import com.groupx.film_server.util.file.PathUtils;
import jakarta.persistence.EntityNotFoundException;
import jakarta.transaction.Transactional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

/**
 * FilmServiceImpl - quản lý CRUD và các thao tác với phim,
 * đồng bộ metadata giữa DB và file metadata.json
 */
@Service
public class FilmServiceImpl implements FilmService {

    private final FilmRepository filmRepository;
    private final TopicRepository topicRepository;
    private final ActorRepository actorRepository;
    private final FavoriteRepository favoriteRepository;
    private final FilmViewRepository filmViewRepository;
    private final FilmProgressRepository filmProgressRepository;
    private final CommentRepository commentRepository;
    private final CommentLikeRepository commentLikeRepository;
    private final FilmMapper filmMapper;
    private final FileMetadataUtils metadataUtils;
    private final PathUtils pathUtils;
    private final ObjectMapper mapper;
    private final double minViewPercent;

    @Autowired
    public FilmServiceImpl(FilmRepository filmRepository,
                           TopicRepository topicRepository,
                           ActorRepository actorRepository,
                           FavoriteRepository favoriteRepository,
                           FilmViewRepository filmViewRepository,
                           FilmProgressRepository filmProgressRepository,
                           CommentRepository commentRepository,
                           CommentLikeRepository commentLikeRepository,
                           FilmMapper filmMapper,
                           FileMetadataUtils metadataUtils,
                           PathUtils pathUtils,
                           @Value("${app.view.min-percent:20}") double minViewPercent) {
        this.filmRepository = filmRepository;
        this.topicRepository = topicRepository;
        this.actorRepository = actorRepository;
        this.favoriteRepository = favoriteRepository;
        this.filmViewRepository = filmViewRepository;
        this.filmProgressRepository = filmProgressRepository;
        this.commentRepository = commentRepository;
        this.commentLikeRepository = commentLikeRepository;
        this.filmMapper = filmMapper;
        this.metadataUtils = metadataUtils;
        this.pathUtils = pathUtils;
        this.minViewPercent = minViewPercent;
        this.mapper = new ObjectMapper().findAndRegisterModules();
    }


    // =======================
    // CRUD
    // =======================

    @Override
    public FilmResponse createFilm(FilmCreateRequest req, String slug) {
        // nếu slug null → create-first
        String finalSlug = (slug == null || slug.isBlank())
                ? metadataUtils.generateSlug(req.getTitle())
                : slug;

        // tạo metadata.json nếu chưa có
        metadataUtils.ensureMetadataExists(finalSlug);

        // khởi tạo entity
        Film f = new Film();
        f.setSlug(finalSlug);
        f.setTitle(req.getTitle());
        f.setOriginalTitle(req.getOriginalTitle());
        f.setEnglishTitle(req.getEnglishTitle());
        f.setAuthor(req.getAuthor());
        f.setDescription(req.getDescription());
        f.setCountry(req.getCountry());
        f.setReleaseDate(req.getReleaseDate());
        f.setVip(Boolean.TRUE.equals(req.getVip()));
        f.setImdbRating(req.getImdbRating() != null ? req.getImdbRating() : 0.0);
        f.setAgeRestriction(req.getAgeRestriction());
        f.setViewCount(0L);
        f.setLikeCount(0L);
        f.setCreatedAt(Instant.now());
        f.setUpdatedAt(Instant.now());

        // gán topics
        if (req.getTopicIds() != null && !req.getTopicIds().isEmpty()) {
            Set<Topic> topics = req.getTopicIds().stream()
                    .map(id -> topicRepository.findById(id)
                            .orElseThrow(() -> new EntityNotFoundException("Topic không tồn tại: " + id)))
                    .collect(Collectors.toSet());
            f.setTopics(topics);
        }

        // gán actors
        if (req.getActorIds() != null && !req.getActorIds().isEmpty()) {
            Set<Actor> actors = req.getActorIds().stream()
                    .map(id -> actorRepository.findById(id)
                            .orElseThrow(() -> new EntityNotFoundException("Actor không tồn tại: " + id)))
                    .collect(Collectors.toSet());
            f.setActors(actors);
        }

        filmRepository.save(f);

        // trả về FilmResponse kèm metadata
        FilmResponse res = filmMapper.toResponse(f);
        res.setMetadata(readMetadataSafe(finalSlug));
        return res;
    }

    @Override
    public FilmResponse updateFilm(UUID filmId, FilmUpdateRequest req) {
        Film f = filmRepository.findById(filmId)
                .orElseThrow(() -> new EntityNotFoundException("Film không tồn tại"));

        // slug immutable → bỏ qua
        if (req.getTitle() != null) f.setTitle(req.getTitle());
        if (req.getOriginalTitle() != null) f.setOriginalTitle(req.getOriginalTitle());
        if (req.getEnglishTitle() != null) f.setEnglishTitle(req.getEnglishTitle());
        if (req.getAuthor() != null) f.setAuthor(req.getAuthor());
        if (req.getDescription() != null) f.setDescription(req.getDescription());
        if (req.getCountry() != null) f.setCountry(req.getCountry());
        if (req.getReleaseDate() != null) f.setReleaseDate(req.getReleaseDate());
        if (req.getVip() != null) f.setVip(req.getVip());
        if (req.getImdbRating() != null) f.setImdbRating(req.getImdbRating());
        if (req.getAgeRestriction() != null) f.setAgeRestriction(req.getAgeRestriction());

        // cập nhật topics
        if (req.getTopicIds() != null) {
            Set<Topic> topics = req.getTopicIds().stream()
                    .map(id -> topicRepository.findById(id)
                            .orElseThrow(() -> new EntityNotFoundException("Topic không tồn tại: " + id)))
                    .collect(Collectors.toSet());
            f.setTopics(topics);
        }

        // cập nhật actors
        if (req.getActorIds() != null) {
            Set<Actor> actors = req.getActorIds().stream()
                    .map(id -> actorRepository.findById(id)
                            .orElseThrow(() -> new EntityNotFoundException("Actor không tồn tại: " + id)))
                    .collect(Collectors.toSet());
            f.setActors(actors);
        }

        f.setUpdatedAt(Instant.now());
        filmRepository.save(f);

        FilmResponse res = filmMapper.toResponse(f);
        res.setMetadata(readMetadataSafe(f.getSlug()));
        return res;
    }

    @Override
    @Transactional
    public void deleteFilm(UUID filmId) {
        Film film = filmRepository.findById(filmId)
                .orElseThrow(() -> new EntityNotFoundException("Film không tồn tại"));

        // --- Xóa dữ liệu comment + like ---
        List<Comment> comments = commentRepository.findByFilmId(filmId);
        if (!comments.isEmpty()) {
            List<UUID> commentIds = comments.stream()
                    .map(Comment::getId)
                    .toList();

            // Xóa like của tất cả comment thuộc film này
            commentLikeRepository.deleteAllByCommentIdIn(commentIds);

            // Xóa comment
            commentRepository.deleteAll(comments);
        }

        // --- Xóa dữ liệu khác ---
        favoriteRepository.deleteAllByFilmId(filmId);
        filmViewRepository.deleteAllByFilmId(filmId);
        filmProgressRepository.deleteAllByFilmId(filmId);

        // --- Xóa file vật lý ---
        metadataUtils.deleteFilmFolder(film.getSlug());

        // --- Xóa record film ---
        filmRepository.delete(film);
    }



    // =======================
    // GET
    // =======================

    @Override
    public FilmResponse getFilmById(UUID filmId, UUID currentUserId) {
        Film f = filmRepository.findById(filmId)
                .orElseThrow(() -> new EntityNotFoundException("Film không tồn tại"));
        FilmResponse res = filmMapper.toResponse(f);
        res.setLiked(currentUserId != null && favoriteRepository.existsByFilmIdAndUserId(filmId, currentUserId));
        res.setMetadata(readMetadataSafe(f.getSlug()));
        return res;
    }

    @Override
    public FilmResponse getFilmBySlug(String slug, UUID currentUserId) {
        Film f = filmRepository.findBySlug(slug)
                .orElseThrow(() -> new EntityNotFoundException("Film không tồn tại"));
        FilmResponse res = filmMapper.toResponse(f);
        res.setLiked(currentUserId != null && favoriteRepository.existsByFilmIdAndUserId(f.getId(), currentUserId));
        res.setMetadata(readMetadataSafe(slug));
        return res;
    }

    @Override
    public FilmMetadataResponse getMetadataBySlug(String slug) {
        return readMetadataSafe(slug);
    }

    // =======================
    // SEARCH
    // =======================

    @Override
    public PagedResponse<FilmResponse> searchFilms(String keyword,
                                                   String topicIds,
                                                   String actorIds,
                                                   String countries,
                                                   String years,
                                                   AgeRestriction ageRestriction,
                                                   String sortBy,
                                                   String direction,
                                                   Pageable pageable,
                                                   UUID currentUserId) {

        Sort.Direction dir = "asc".equalsIgnoreCase(direction)
                ? Sort.Direction.ASC : Sort.Direction.DESC;
        String sortField = (sortBy == null || sortBy.isBlank()) ? "createdAt" : sortBy;
        Pageable p = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(dir, sortField));

        // KHỞI TẠO SPEC KHÔNG DÙNG where()
        Specification<Film> spec = (root, query, cb) -> cb.conjunction();
        spec = spec.and(FilmSpecifications.keywordLike(keyword));
        spec = spec.and(FilmSpecifications.topicsIn(topicIds));
        spec = spec.and(FilmSpecifications.actorsIn(actorIds));
        spec = spec.and(FilmSpecifications.countriesIn(countries));
        spec = spec.and(FilmSpecifications.releaseYearsIn(years));
        spec = spec.and(FilmSpecifications.ageRestrictionEq(ageRestriction));

        Page<Film> page = filmRepository.findAll(spec, p);

        Set<UUID> likedIds = currentUserId != null
                ? favoriteRepository.findByUserId(currentUserId)
                .stream()
                .map(Favorite::getFilmId)
                .collect(Collectors.toSet())
                : Set.of();

        List<FilmResponse> content = page.getContent().stream().map(f -> {
            FilmResponse r = filmMapper.toResponse(f);
            r.setLiked(currentUserId != null && likedIds.contains(f.getId()));
            r.setMetadata(readMetadataSafe(f.getSlug()));
            return r;
        }).toList();

        PagedResponse<FilmResponse> res = new PagedResponse<>();
        res.setContent(content);
        res.setTotalElements(page.getTotalElements());
        res.setTotalPages(page.getTotalPages());
        res.setPage(page.getNumber());
        res.setSize(page.getSize());
        res.setLast(page.isLast());
        return res;
    }


    // =======================
    // VIEW & PROGRESS
    // =======================

    @Override
    public void logView(UUID filmId, UUID userId, String ip, long second) {
        Film film = filmRepository.findById(filmId)
                .orElseThrow(() -> new EntityNotFoundException("Film không tồn tại"));

        // Lấy duration từ metadata
        FilmMetadataResponse meta = readMetadataSafe(film.getSlug());
        long duration = (meta != null && meta.getDuration() != null && meta.getDuration() > 0)
                ? meta.getDuration() : 1L;
        long thresholdSeconds = (long) Math.ceil(duration * (minViewPercent / 100.0));

        Optional<FilmView> lastOpt = (userId != null)
                ? filmViewRepository.findFirstByFilmIdAndUserIdOrderByUpdatedAtDesc(filmId, userId)
                : filmViewRepository.findFirstByFilmIdAndIpAddressOrderByUpdatedAtDesc(filmId, ip);

        boolean shouldIncrease = false;

        if (lastOpt.isPresent()) {
            FilmView last = lastOpt.get();
            long prevSecond = last.getLastViewSecond();
            long delta = Math.abs(second - prevSecond);
            if (delta >= thresholdSeconds) shouldIncrease = true;
            last.setLastViewSecond(Math.max(prevSecond, second));
            last.setUpdatedAt(Instant.now());
            if (userId != null) last.setUserId(userId);
            if (ip != null && (last.getIpAddress() == null || last.getIpAddress().isBlank()))
                last.setIpAddress(ip);
            filmViewRepository.save(last);
        } else {
            if (second >= thresholdSeconds) shouldIncrease = true;
            filmViewRepository.save(FilmView.builder()
                    .filmId(filmId).userId(userId).ipAddress(ip)
                    .lastViewSecond(second)
                    .createdAt(Instant.now())
                    .updatedAt(Instant.now())
                    .build());
        }

        if (shouldIncrease) {
            film.setViewCount(film.getViewCount() + 1);
            film.setUpdatedAt(Instant.now());
            filmRepository.save(film);
        }

        if (userId != null) {
            filmProgressRepository.findByFilmIdAndUserId(filmId, userId)
                    .ifPresentOrElse(p -> {
                        p.setLastViewSecond(Math.max(p.getLastViewSecond(), second));
                        p.setUpdatedAt(Instant.now());
                        filmProgressRepository.save(p);
                    }, () -> filmProgressRepository.save(FilmProgress.builder()
                            .filmId(filmId).userId(userId)
                            .lastViewSecond(second)
                            .createdAt(Instant.now())
                            .updatedAt(Instant.now())
                            .build()));
        }
    }

    @Override
    public FilmProgressResponse getProgress(UUID filmId, UUID userId) {
        FilmProgressResponse res = new FilmProgressResponse();

        if (userId == null) {
            res.setWatchedSecond(0);
            res.setWatchedPercent(0);
            res.setWatchedAt(null);
            return res;
        }

        Optional<FilmProgress> opt = filmProgressRepository.findByFilmIdAndUserId(filmId, userId);
        long second = opt.map(FilmProgress::getLastViewSecond).orElse(0L);

        Film film = filmRepository.findById(filmId)
                .orElseThrow(() -> new EntityNotFoundException("Film không tồn tại"));
        FilmMetadataResponse meta = readMetadataSafe(film.getSlug());

        long duration = (meta != null && meta.getDuration() != null && meta.getDuration() > 0)
                ? meta.getDuration() : 1L;
        double percent = Math.min(100.0, (second * 100.0) / duration);

        res.setWatchedSecond(second);
        res.setWatchedPercent(percent);
        res.setWatchedAt(opt.map(FilmProgress::getUpdatedAt).orElse(null));
        return res;
    }

    // =======================
    // HISTORY
    // =======================

    @Override
    public PagedResponse<WatchedFilmResponse> getHistory(UUID userId, Pageable pageable) {
        Page<FilmProgress> progressPage = filmProgressRepository.findByUserId(userId, pageable);
        List<UUID> filmIds = progressPage.getContent().stream()
                .map(FilmProgress::getFilmId)
                .toList();

        Map<UUID, Film> filmMap = filmRepository.findAllById(filmIds).stream()
                .collect(Collectors.toMap(Film::getId, f -> f));

        Set<UUID> likedFilmIds = userId != null
                ? favoriteRepository.findByUserId(userId).stream()
                .map(Favorite::getFilmId)
                .collect(Collectors.toSet())
                : Set.of();

        List<WatchedFilmResponse> content = progressPage.getContent().stream()
                .map(p -> {
                    Film film = filmMap.get(p.getFilmId());
                    if (film == null) return null;

                    FilmResponse filmRes = filmMapper.toResponse(film);
                    filmRes.setLiked(likedFilmIds.contains(film.getId()));
                    filmRes.setMetadata(readMetadataSafe(film.getSlug()));

                    WatchedFilmResponse res = new WatchedFilmResponse();
                    res.setFilm(filmRes);
                    res.setWatchedSecond(p.getLastViewSecond());
                    res.setWatchedAt(p.getUpdatedAt());

                    long duration = Optional.ofNullable(filmRes.getMetadata())
                            .map(FilmMetadataResponse::getDuration)
                            .orElse(1L);
                    double percent = Math.min(100.0, (p.getLastViewSecond() * 100.0) / duration);
                    res.setWatchedPercent(percent);
                    return res;
                })
                .filter(Objects::nonNull)
                .toList();

        PagedResponse<WatchedFilmResponse> result = new PagedResponse<>();
        result.setContent(content);
        result.setPage(progressPage.getNumber());
        result.setSize(progressPage.getSize());
        result.setTotalPages(progressPage.getTotalPages());
        result.setTotalElements(progressPage.getTotalElements());
        result.setLast(progressPage.isLast());
        return result;
    }

    // =======================
    // FAVORITE
    // =======================

    @Override
    public boolean toggleFavorite(UUID filmId, UUID userId) {
        if (userId == null)
            throw new AppException(HttpStatus.UNAUTHORIZED, "Bạn cần đăng nhập để yêu thích phim");

        Film film = filmRepository.findById(filmId)
                .orElseThrow(() -> new EntityNotFoundException("Film không tồn tại"));

        Optional<Favorite> opt = favoriteRepository.findByFilmIdAndUserId(filmId, userId);
        boolean isNowLiked;
        if (opt.isPresent()) {
            favoriteRepository.delete(opt.get());
            film.setLikeCount(Math.max(0L, film.getLikeCount() - 1));
            isNowLiked = false;
        } else {
            favoriteRepository.save(Favorite.builder()
                    .filmId(filmId).userId(userId)
                    .createdAt(Instant.now())
                    .build());
            film.setLikeCount(film.getLikeCount() + 1);
            isNowLiked = true;
        }

        film.setUpdatedAt(Instant.now());
        filmRepository.save(film);
        return isNowLiked;
    }

    @Override
    public PagedResponse<FavoriteFilmResponse> getFavorites(UUID userId, Pageable pageable) {
        Page<Favorite> favPage = favoriteRepository.findByUserId(userId, pageable);
        List<UUID> filmIds = favPage.getContent().stream().map(Favorite::getFilmId).toList();

        Map<UUID, Film> filmMap = filmRepository.findAllById(filmIds).stream()
                .collect(Collectors.toMap(Film::getId, f -> f));

        Set<UUID> likedIds = favoriteRepository.findByUserId(userId).stream()
                .map(Favorite::getFilmId)
                .collect(Collectors.toSet());

        List<FavoriteFilmResponse> content = favPage.getContent().stream()
                .map(fav -> {
                    Film film = filmMap.get(fav.getFilmId());
                    if (film == null) return null;

                    FilmResponse filmRes = filmMapper.toResponse(film);
                    filmRes.setLiked(likedIds.contains(film.getId()));
                    filmRes.setMetadata(readMetadataSafe(film.getSlug()));

                    FavoriteFilmResponse res = new FavoriteFilmResponse();
                    res.setFilm(filmRes);
                    res.setFavoritedAt(fav.getCreatedAt());
                    return res;
                })
                .filter(Objects::nonNull)
                .toList();

        PagedResponse<FavoriteFilmResponse> res = new PagedResponse<>();
        res.setContent(content);
        res.setTotalElements(favPage.getTotalElements());
        res.setTotalPages(favPage.getTotalPages());
        res.setPage(favPage.getNumber());
        res.setSize(favPage.getSize());
        res.setLast(favPage.isLast());
        return res;
    }


    // =======================
    // INTERNAL HELPERS
    // =======================

    private FilmMetadataResponse readMetadataSafe(String slug) {
        try {
            Map<String, Object> data = metadataUtils.readMetadata(slug);
            if (data == null || data.isEmpty()) return null;
            return mapper.convertValue(data, FilmMetadataResponse.class);
        } catch (Exception e) {
            throw new AppException(HttpStatus.INTERNAL_SERVER_ERROR, "Không thể đọc metadata của slug=" + slug, e);
        }
    }
}
