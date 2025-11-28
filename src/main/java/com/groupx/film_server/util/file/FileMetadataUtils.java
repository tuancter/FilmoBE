package com.groupx.film_server.util.file;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.groupx.film_server.exception.AppException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.text.Normalizer;

/**
 * FileMetadataUtils - quản lý metadata.json cho mỗi film slug.
 *
 * Sections:
 *  - HELPERS: generateSlug, resolve paths
 *  - CRUD: ensureMetadataExists, readMetadata, writeMetadata, mergeMetadata
 *  - ADMIN: deleteFilmFolder
 */
@Component
public class FileMetadataUtils {

    private static final Logger log = LoggerFactory.getLogger(FileMetadataUtils.class);

    private final PathUtils pathUtils;
    private final ObjectMapper mapper;

    // Lock per slug to avoid concurrent write conflicts
    private final ConcurrentHashMap<String, ReentrantLock> slugLocks = new ConcurrentHashMap<>();

    public FileMetadataUtils(PathUtils pathUtils) {
        this.pathUtils = pathUtils;
        this.mapper = new ObjectMapper().findAndRegisterModules();
    }

    // ----------------------
    // HELPERS
    // ----------------------
    public String generateSlug(String baseName) {
        if (baseName == null || baseName.isBlank()) {
            return "film-" + UUID.randomUUID().toString().substring(0, 8);
        }

        // 1. Loại bỏ dấu tiếng Việt
        String noAccent = Normalizer.normalize(baseName, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", ""); // Xóa các dấu tổ hợp

        // 2. Xử lý đặc biệt cho "đ"
        noAccent = noAccent.replace("đ", "d").replace("Đ", "D");

        // 3. Tạo slug
        String normalized = noAccent.trim().toLowerCase()
                .replaceAll("[^a-z0-9\\s-]", "")   // bỏ ký tự không hợp lệ
                .replaceAll("\\s+", "-");          // đổi khoảng trắng → dấu gạch

        return normalized + "-" + UUID.randomUUID().toString().substring(0, 6);
    }

    private ReentrantLock lockFor(String slug) {
        return slugLocks.computeIfAbsent(slug, s -> new ReentrantLock());
    }

    private Path metadataPath(String slug) {
        return pathUtils.metadataPath(slug);
    }

    private Path filmFolder(String slug) {
        return pathUtils.filmFolder(slug);
    }

    // ----------------------
    // CRUD
    // ----------------------
    /**
     * Đảm bảo folder + metadata.json tồn tại
     */
    public void ensureMetadataExists(String slug) {
        Objects.requireNonNull(slug, "slug is required");
        ReentrantLock lock = lockFor(slug);
        lock.lock();
        try {
            Path folder = filmFolder(slug);
            Files.createDirectories(folder);

            Path md = metadataPath(slug);
            if (Files.exists(md)) {
                return;
            }
            Map<String, Object> defaultMeta = buildDefaultMetadata(slug);
            writeMetadataInternal(md, defaultMeta);
            log.info("Tạo metadata mặc định cho slug={}", slug);
        } catch (IOException e) {
            throw new AppException(HttpStatus.INTERNAL_SERVER_ERROR, "Không thể tạo metadata cho slug: " + slug, e);
        } finally {
            lock.unlock();
        }
    }

    /**
     * Đọc metadata (trả về empty map nếu không tồn tại)
     */
    public Map<String, Object> readMetadata(String slug) {
        Objects.requireNonNull(slug, "slug is required");
        Path md = metadataPath(slug);
        if (!Files.exists(md)) return new HashMap<>();
        try {
            return mapper.readValue(md.toFile(), new TypeReference<>() {});
        } catch (IOException e) {
            throw new AppException(HttpStatus.INTERNAL_SERVER_ERROR, "Không thể đọc metadata của slug: " + slug, e);
        }
    }

    /**
     * Ghi đè toàn bộ metadata (atomic)
     */
    public void writeMetadata(String slug, Map<String, Object> data) {
        Objects.requireNonNull(slug, "slug is required");
        ReentrantLock lock = lockFor(slug);
        lock.lock();
        try {
            Path md = metadataPath(slug);
            data.put("updatedAt", Instant.now().toString());
            writeMetadataInternal(md, data);
        } finally {
            lock.unlock();
        }
    }

    /**
     * Merge partial patch vào metadata hiện có
     */
    @SuppressWarnings("unchecked")
    public void mergeMetadata(String slug, Map<String, Object> patch) {
        Objects.requireNonNull(slug, "slug is required");
        ReentrantLock lock = lockFor(slug);
        lock.lock();
        try {
            Map<String, Object> current = readMetadata(slug);
            mergeRecursive(current, patch);
            current.put("updatedAt", Instant.now().toString());
            writeMetadataInternal(metadataPath(slug), current);
        } finally {
            lock.unlock();
        }
    }

    // ----------------------
    // ADMIN
    // ----------------------
    /**
     * Xóa toàn bộ folder film (metadata + assets) an toàn.
     */
    public void deleteFilmFolder(String slug) {
        Objects.requireNonNull(slug, "slug is required");
        ReentrantLock lock = lockFor(slug);
        lock.lock();
        try {
            Path folder = filmFolder(slug);
            if (!Files.exists(folder)) return;

            // dùng Files.walk và Files.deleteIfExists để đảm bảo xóa an toàn
            try (var stream = Files.walk(folder)) {
                stream.sorted(Comparator.reverseOrder())
                        .forEach(p -> {
                            try {
                                Files.deleteIfExists(p);
                            } catch (Exception ex) {
                                log.warn("Không thể xóa: {} -> {}", p, ex.getMessage());
                            }
                        });
            }
            slugLocks.remove(slug);
            log.info("Đã xóa folder film slug={}", slug);
        } catch (IOException e) {
            throw new AppException(HttpStatus.INTERNAL_SERVER_ERROR, "Không thể xóa folder film: " + slug, e);
        } finally {
            lock.unlock();
        }
    }


    // ----------------------
    // INTERNAL HELPERS
    // ----------------------
    private void writeMetadataInternal(Path target, Map<String, Object> data) {
        try {
            Path tmp = target.resolveSibling(target.getFileName().toString() + ".tmp");
            // ensure parent
            Files.createDirectories(target.getParent());

            mapper.writerWithDefaultPrettyPrinter().writeValue(tmp.toFile(), data);

            // atomic move if possible
            try {
                Files.move(tmp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new AppException(HttpStatus.INTERNAL_SERVER_ERROR, "Lỗi khi ghi metadata: " + target, e);
        }
    }

    @SuppressWarnings("unchecked")
    private void mergeRecursive(Map<String, Object> target, Map<String, Object> patch) {
        if (patch == null) return;
        for (Map.Entry<String, Object> e : patch.entrySet()) {
            String key = e.getKey();
            Object val = e.getValue();
            Object cur = target.get(key);
            if (val instanceof Map && cur instanceof Map) {
                mergeRecursive((Map<String, Object>) cur, (Map<String, Object>) val);
            } else {
                target.put(key, val);
            }
        }
    }

    private Map<String, Object> buildDefaultMetadata(String slug) {
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("slug", slug);
        meta.put("duration", null);
        meta.put("quality", null);
        meta.put("previewGenerated", false);
        meta.put("hlsGenerated", false);

        Map<String, Object> assets = new LinkedHashMap<>();
        assets.put("video", null);
        assets.put("hls", null);
        assets.put("poster", null);
        assets.put("thumbnail", null);

        Map<String, Object> preview = new LinkedHashMap<>();
        preview.put("path", "images/preview/");
        preview.put("vtt", "images/preview/preview.vtt");
        assets.put("preview", preview);

        assets.put("subtitles", new ArrayList<Map<String, String>>());
        meta.put("assets", assets);

        meta.put("createdAt", Instant.now().toString());
        meta.put("updatedAt", Instant.now().toString());
        return meta;
    }
}
