package com.groupx.film_server.service.impl;

import com.groupx.film_server.dto.request.ActorRequest;
import com.groupx.film_server.dto.request.UserUpdateRequest;
import com.groupx.film_server.dto.response.UserResponse;
import com.groupx.film_server.exception.AppException;
import com.groupx.film_server.service.UploadService;
import com.groupx.film_server.util.file.FileUtil;
import com.groupx.film_server.util.file.FileMetadataUtils;
import com.groupx.film_server.util.file.PathUtils;
import com.groupx.film_server.util.ffmpeg.FFProbeInfo;
import com.groupx.film_server.util.ffmpeg.FFmpegUtils;
import com.groupx.film_server.util.ffmpeg.HlsGenerator;
import com.groupx.film_server.util.ffmpeg.PreviewGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.locks.ReentrantLock;

/**
 * UploadServiceImpl - xử lý upload file (avatar, film, thumbnail, poster, subtitle)
 *
 * Các thay đổi chính:
 * - uploadAvatar / uploadThumbnail / uploadPoster / uploadSubtitle trả về String path.
 * - Trước khi upload thumbnail/poster/subtitle kiểm tra slug tồn tại, nếu không -> AppException.
 * - Sử dụng lock per-slug để tránh race khi cập nhật metadata.json.
 * - Giảm IO: read metadata 1 lần, modify, write 1 lần.
 * - Dùng ExecutorService được inject để chạy các task async (preview/hls).
 */
@Service
public class UploadServiceImpl implements UploadService {

    private static final Logger log = LoggerFactory.getLogger(UploadServiceImpl.class);

    private final PathUtils pathUtils;
    private final FileMetadataUtils metadataUtils;
    private final FFmpegUtils ffmpegUtils;
    private final HlsGenerator hlsGenerator;
    private final PreviewGenerator previewGenerator;
    private final UserServiceImpl userService;
    private final ActorServiceImpl actorService;
    private final ExecutorService uploadExecutor;

    // locks per slug to avoid concurrent metadata write collisions
    private final ConcurrentHashMap<String, ReentrantLock> metadataLocks = new ConcurrentHashMap<>();

    public UploadServiceImpl(
            PathUtils pathUtils,
            FileMetadataUtils metadataUtils,
            FFmpegUtils ffmpegUtils,
            HlsGenerator hlsGenerator,
            PreviewGenerator previewGenerator,
            UserServiceImpl userService,
            ActorServiceImpl actorService,
            ExecutorService uploadExecutor
    ) {
        this.pathUtils = pathUtils;
        this.metadataUtils = metadataUtils;
        this.ffmpegUtils = ffmpegUtils;
        this.hlsGenerator = hlsGenerator;
        this.previewGenerator = previewGenerator;
        this.userService = userService;
        this.actorService = actorService;
        this.uploadExecutor = uploadExecutor;
    }

    // ---------- Helper log ----------
    private void logStep(String slug, String msg) {
        if (slug == null) {
            log.info("[upload] {}", msg);
        } else {
            log.info("[{}] {}", slug, msg);
        }
    }

    private ReentrantLock lockFor(String slug) {
        return metadataLocks.computeIfAbsent(slug, s -> new ReentrantLock());
    }

    // ======== UPLOAD AVATAR ========
    @Override
    public String uploadAvatar(MultipartFile file, String type, UUID id) {
        if (file == null || file.isEmpty())
            throw new AppException(HttpStatus.BAD_REQUEST, "Thiếu file tải lên");
        if (type == null || id == null)
            throw new AppException(HttpStatus.BAD_REQUEST, "Thiếu tham số type hoặc id");

        FileUtil.validateExtension(file.getOriginalFilename(), "png", "jpg", "jpeg", "webp");

        Path targetDir = switch (type.toLowerCase()) {
            case "user" -> pathUtils.avatarUserPath();
            case "actor" -> pathUtils.avatarActorPath();
            default -> throw new AppException(HttpStatus.BAD_REQUEST, "Type không hợp lệ (user/actor)");
        };

        FileUtil.ensureDir(targetDir.toString());
        Path dest = targetDir.resolve(id + ".webp");

        // Save stream-wise to avoid buffering entire file in memory
        try {
            Files.copy(file.getInputStream(), dest, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            log.error("Failed to save avatar file: {}", e.getMessage(), e);
            throw new AppException(HttpStatus.INTERNAL_SERVER_ERROR, "Lưu file avatar thất bại");
        }

        String avatarPath = "media/avatars/" + type.toLowerCase() + "/" + id + ".webp";
        logStep(null, "Avatar saved: " + dest.toString());

        if (type.equalsIgnoreCase("user")) {
            UserUpdateRequest partial = new UserUpdateRequest();
            partial.setAvatarURL(avatarPath);
            userService.updateProfile(id, partial);
            logStep(null, "User avatarURL updated for id=" + id);
        } else if (type.equalsIgnoreCase("actor")) {
            ActorRequest partial = new ActorRequest();
            partial.setAvatarURL(avatarPath);
            actorService.update(id, partial);
            logStep(null, "Actor avatarURL updated for id=" + id);
        } else {
            throw new AppException(HttpStatus.BAD_REQUEST, "Loại avatar không hợp lệ (user hoặc actor)");
        }

        return avatarPath;
    }

    // ======== UPLOAD FILM ========
    /**
     * Upload video file.
     * - Nếu slug == null -> generate slug (upload-first flow)
     * - ensureMetadataExists(slug)
     * - save original.mp4, probe, update metadata.json, trigger preview & hls async
     * - trả về slug để frontend gọi tiếp createFilm (create-first) hoặc update nếu cần
     */
    @Override
    public String uploadFilm(MultipartFile file, String title, String slug) {
        if (file == null || file.isEmpty())
            throw new AppException(HttpStatus.BAD_REQUEST, "Thiếu file tải lên");
        FileUtil.validateExtension(file.getOriginalFilename(), "mp4");

        // 1. Sinh slug nếu chưa có
        String finalSlug = (slug == null || slug.isBlank())
                ? metadataUtils.generateSlug(title != null ? title : FileUtil.removeExtension(file.getOriginalFilename()))
                : slug;

        logStep(finalSlug, "Start upload film");

        // 2. Nếu slug đã tồn tại -> dọn dẹp preview/HLS cũ
        Path filmDir = pathUtils.filmFolder(finalSlug);
        if (Files.exists(filmDir)) {
            logStep(finalSlug, "Slug existed → cleaning old previews & HLS");
            try {
                Path previewDir = pathUtils.previewPath(finalSlug);
                Path hlsDir = pathUtils.hlsRoot(finalSlug);
                if (Files.exists(previewDir)) {
                    Files.walk(previewDir)
                            .sorted(Comparator.reverseOrder())
                            .forEach(p -> p.toFile().delete());
                }
                if (Files.exists(hlsDir)) {
                    Files.walk(hlsDir)
                            .sorted(Comparator.reverseOrder())
                            .forEach(p -> p.toFile().delete());
                }
            } catch (Exception e) {
                log.warn("[{}] Failed to clean old previews/HLS: {}", finalSlug, e.getMessage());
            }
        }

        // 3. Đảm bảo metadata.json tồn tại
        metadataUtils.ensureMetadataExists(finalSlug);
        logStep(finalSlug, "Ensured metadata.json exists");

        // 4. Lưu file gốc
        Path videoDir = pathUtils.videosPath(finalSlug);
        FileUtil.ensureDir(videoDir.toString());
        Path dest = videoDir.resolve("original.mp4");
        try {
            Files.copy(file.getInputStream(), dest, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            log.error("[{}] Failed to save original video: {}", finalSlug, e.getMessage(), e);
            throw new AppException(HttpStatus.INTERNAL_SERVER_ERROR, "Lưu video thất bại");
        }
        logStep(finalSlug, "Saved original video: " + dest);

        // 5. Probe để lấy duration, quality
        FFProbeInfo info = ffmpegUtils.probe(dest.toString());
        logStep(finalSlug, String.format("Probed video: duration=%.2fs, %dx%d (%s)",
                info.getDurationSeconds(), info.getWidth(), info.getHeight(), info.getQualityLabel()));

        // 6. Ghi metadata cơ bản — dùng lock để tránh race
        ReentrantLock lock = lockFor(finalSlug);
        lock.lock();
        try {
            Map<String, Object> patch = new LinkedHashMap<>();
            patch.put("duration", info.getDurationSeconds());
            patch.put("quality", info.getQualityLabel());
            patch.put("assets", Map.of("video", "videos/original.mp4"));
            // Prefer metadataUtils.mergeMetadata (if it handles atomic write)
            metadataUtils.mergeMetadata(finalSlug, patch);
            logStep(finalSlug, "Updated metadata (duration, quality, video path)");
        } finally {
            lock.unlock();
        }

        // 7. Chạy preview + HLS async (dùng injected executor)
        CompletableFuture.runAsync(() -> {
            try {
                logStep(finalSlug, "Async → start preview generation");
                previewGenerator.generatePreview(finalSlug);
                logStep(finalSlug, "Async → finished preview generation");
            } catch (Exception e) {
                log.error("[{}] Preview generation failed: {}", finalSlug, e.getMessage(), e);
            }
        }, uploadExecutor);

        CompletableFuture.runAsync(() -> {
            try {
                logStep(finalSlug, "Async → start HLS generation");
                hlsGenerator.generateHls(finalSlug);
                logStep(finalSlug, "Async → finished HLS generation");
            } catch (Exception e) {
                log.error("[{}] HLS generation failed: {}", finalSlug, e.getMessage(), e);
            }
        }, uploadExecutor);

        // 8. Trả slug
        logStep(finalSlug, "Upload film finished → returning slug");
        return finalSlug;
    }


    // ======== UPLOAD THUMBNAIL ========
    @Override
    public String uploadThumbnail(MultipartFile file, String slug) {
        if (file == null || file.isEmpty())
            throw new AppException(HttpStatus.BAD_REQUEST, "Thiếu file tải lên");
        if (slug == null || slug.isBlank())
            throw new AppException(HttpStatus.BAD_REQUEST, "Thiếu slug");

        FileUtil.validateExtension(file.getOriginalFilename(), "png", "jpg", "jpeg", "webp");

        // Check slug exists — do NOT auto-create
        Path filmDir = pathUtils.filmFolder(slug);
        if (!Files.exists(filmDir)) {
            logStep(slug, "Upload thumbnail failed: slug chưa tồn tại");
            throw new AppException(HttpStatus.BAD_REQUEST, "Slug chưa tồn tại: " + slug);
        }

        metadataUtils.ensureMetadataExists(slug); // should be safe; ensures metadata present
        Path imageDir = pathUtils.imagesPath(slug);
        FileUtil.ensureDir(imageDir.toString());

        Path dest = imageDir.resolve("thumbnail.webp");
        try {
            Files.copy(file.getInputStream(), dest, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            log.error("[{}] Failed to save thumbnail: {}", slug, e.getMessage(), e);
            throw new AppException(HttpStatus.INTERNAL_SERVER_ERROR, "Lưu thumbnail thất bại");
        }

        // Update metadata with lock and single write
        ReentrantLock lock = lockFor(slug);
        lock.lock();
        try {
            // Prefer to read-modify-write once
            Map<String, Object> meta = metadataUtils.readMetadata(slug);
            Map<String, Object> assets = (meta != null && meta.get("assets") instanceof Map)
                    ? new LinkedHashMap<>((Map) meta.get("assets"))
                    : new LinkedHashMap<>();
            assets.put("thumbnail", "images/thumbnail.webp");
            meta = meta == null ? new LinkedHashMap<>() : new LinkedHashMap<>(meta);
            meta.put("assets", assets);
            metadataUtils.writeMetadata(slug, meta);
        } finally {
            lock.unlock();
        }

        logStep(slug, "Uploaded thumbnail and updated metadata");
        // Return path relative to slug (as requested)
        return "images/thumbnail.webp";
    }

    // ======== UPLOAD POSTER ========
    @Override
    public String uploadPoster(MultipartFile file, String slug) {
        if (file == null || file.isEmpty())
            throw new AppException(HttpStatus.BAD_REQUEST, "Thiếu file tải lên");
        if (slug == null || slug.isBlank())
            throw new AppException(HttpStatus.BAD_REQUEST, "Thiếu slug");

        FileUtil.validateExtension(file.getOriginalFilename(), "png", "jpg", "jpeg", "webp");

        // Check slug exists — do NOT auto-create
        Path filmDir = pathUtils.filmFolder(slug);
        if (!Files.exists(filmDir)) {
            logStep(slug, "Upload poster failed: slug chưa tồn tại");
            throw new AppException(HttpStatus.BAD_REQUEST, "Slug chưa tồn tại: " + slug);
        }

        metadataUtils.ensureMetadataExists(slug);
        Path imageDir = pathUtils.imagesPath(slug);
        FileUtil.ensureDir(imageDir.toString());

        Path dest = imageDir.resolve("poster.webp");
        try {
            Files.copy(file.getInputStream(), dest, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            log.error("[{}] Failed to save poster: {}", slug, e.getMessage(), e);
            throw new AppException(HttpStatus.INTERNAL_SERVER_ERROR, "Lưu poster thất bại");
        }

        // Update metadata with lock and single write
        ReentrantLock lock = lockFor(slug);
        lock.lock();
        try {
            Map<String, Object> meta = metadataUtils.readMetadata(slug);
            Map<String, Object> assets = (meta != null && meta.get("assets") instanceof Map)
                    ? new LinkedHashMap<>((Map) meta.get("assets"))
                    : new LinkedHashMap<>();
            assets.put("poster", "images/poster.webp");
            meta = meta == null ? new LinkedHashMap<>() : new LinkedHashMap<>(meta);
            meta.put("assets", assets);
            metadataUtils.writeMetadata(slug, meta);
        } finally {
            lock.unlock();
        }

        logStep(slug, "Uploaded poster and updated metadata");
        return "images/poster.webp";
    }

    // ======== UPLOAD SUBTITLE ========
    @Override
    public String uploadSubtitle(MultipartFile file, String slug, String lang) {
        // ===== Validate đầu vào =====
        if (file == null || file.isEmpty())
            throw new AppException(HttpStatus.BAD_REQUEST, "Thiếu file tải lên");
        if (slug == null || slug.isBlank())
            throw new AppException(HttpStatus.BAD_REQUEST, "Thiếu hoặc slug không hợp lệ");
        if (lang == null || lang.isBlank())
            throw new AppException(HttpStatus.BAD_REQUEST, "Thiếu hoặc lang không hợp lệ");

        FileUtil.validateExtension(file.getOriginalFilename(), "vtt");

        // ===== Kiểm tra slug hợp lệ =====
        Path filmDir = pathUtils.filmFolder(slug);
        if (!Files.exists(filmDir) || !Files.isDirectory(filmDir)) {
            logStep(slug, "Upload subtitle failed: slug chưa tồn tại hoặc thư mục film không hợp lệ");
            throw new AppException(HttpStatus.BAD_REQUEST, "Slug chưa tồn tại hoặc không hợp lệ: " + slug);
        }

        // ===== Đảm bảo metadata tồn tại =====
        metadataUtils.ensureMetadataExists(slug);
        Path subDir = pathUtils.subtitlesPath(slug);
        FileUtil.ensureDir(subDir.toString());

        Path dest = subDir.resolve(lang + ".vtt");

        // ===== Lưu file phụ đề =====
        try {
            Files.copy(file.getInputStream(), dest, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            log.error("[{}] Failed to save subtitle: {}", slug, e.getMessage(), e);
            throw new AppException(HttpStatus.INTERNAL_SERVER_ERROR, "Lưu subtitle thất bại");
        }

        // ===== Cập nhật metadata =====
        ReentrantLock lock = lockFor(slug);
        lock.lock();
        try {
            Map<String, Object> meta = metadataUtils.readMetadata(slug);

            // Lấy assets an toàn, tránh lỗi generic type
            @SuppressWarnings("unchecked")
            Map<String, Object> assets = (meta != null && meta.get("assets") instanceof Map<?, ?> m)
                    ? new LinkedHashMap<>((Map<String, Object>) m)
                    : new LinkedHashMap<>();

            // Giữ danh sách phụ đề cũ, loại bỏ nếu trùng lang
            List<Map<String, String>> subs = new ArrayList<>();
            if (assets.get("subtitles") instanceof List<?>) {
                for (Object o : (List<?>) assets.get("subtitles")) {
                    if (o instanceof Map<?, ?> m) {
                        String existingLang = String.valueOf(m.get("lang"));
                        if (!lang.equalsIgnoreCase(existingLang)) {
                            Map<String, String> keep = new LinkedHashMap<>();
                            keep.put("lang", existingLang);
                            keep.put("path", String.valueOf(m.get("path")));
                            subs.add(keep);
                        }
                    }
                }
            }

            // Thêm phụ đề mới
            Map<String, String> newSub = new LinkedHashMap<>();
            newSub.put("lang", lang);
            newSub.put("path", "subtitles/" + lang + ".vtt");
            subs.add(newSub);

            // Ghi lại vào metadata
            assets.put("subtitles", subs);
            meta = meta == null ? new LinkedHashMap<>() : new LinkedHashMap<>(meta);
            meta.put("assets", assets);
            metadataUtils.writeMetadata(slug, meta);

        } finally {
            lock.unlock();
        }

        logStep(slug, "Uploaded subtitle (" + lang + ") and updated metadata");
        return "subtitles/" + lang + ".vtt";
    }

    // ======== DELETE SUBTITLE ========
    @Override
    public void deleteSubtitle(String slug, String lang) {
        if (slug == null || lang == null)
            throw new AppException(HttpStatus.BAD_REQUEST, "Thiếu slug hoặc lang");

        Path subPath = pathUtils.subtitlesPath(slug).resolve(lang + ".vtt");
        if (FileUtil.deleteFile(subPath.toString())) {
            logStep(slug, "Deleted subtitle file: " + subPath);
        }

        ReentrantLock lock = lockFor(slug);
        lock.lock();
        try {
            Map<String, Object> meta = metadataUtils.readMetadata(slug);
            if (meta != null) {
                Map<String, Object> assets = (meta.get("assets") instanceof Map)
                        ? new LinkedHashMap<>((Map) meta.get("assets"))
                        : null;
                if (assets != null) {
                    List<Map<String, String>> subs = (List<Map<String, String>>) assets.get("subtitles");
                    if (subs != null) {
                        subs.removeIf(s -> s.get("lang").equals(lang));
                        // write back
                        meta.put("assets", assets);
                        metadataUtils.writeMetadata(slug, meta);
                    }
                }
            }
        } finally {
            lock.unlock();
        }

        logStep(slug, "Updated metadata after deleting subtitle " + lang);
    }
}
