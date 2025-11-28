package com.groupx.film_server.util.file;

import com.groupx.film_server.exception.AppException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Path helpers - xây dựng các đường dẫn vật lý trong storage theo config.
 * Có bổ sung validateSlug để tránh slug null / trống / whitespace.
 */
@Component
public class PathUtils {

    @Value("${app.media.base-path:storage}")
    private String basePath;

    @Value("${app.media.films-path:${app.media.base-path}/films}")
    private String filmsPath;

    @Value("${app.media.avatars-path:${app.media.base-path}/avatars}")
    private String avatarsPath;

    // ======== Base paths ========

    public Path getBasePath() {
        return Paths.get(basePath);
    }

    public Path getFilmsPath() {
        return Paths.get(filmsPath);
    }

    public Path getAvatarsPath() {
        return Paths.get(avatarsPath);
    }

    // ======== Slug-based paths ========

    /** Kiểm tra slug hợp lệ */
    private void validateSlug(String slug) {
        if (slug == null || slug.isBlank()) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Slug không hợp lệ hoặc bị trống");
        }
        if (slug.contains("/") || slug.contains("\\") || slug.contains("..")) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Slug chứa ký tự không hợp lệ");
        }
    }

    /** Thư mục film theo slug: {filmsPath}/{slug} */
    public Path filmFolder(String slug) {
        validateSlug(slug);
        return getFilmsPath().resolve(slug);
    }

    /** Path metadata.json cho slug */
    public Path metadataPath(String slug) {
        validateSlug(slug);
        return filmFolder(slug).resolve("metadata.json");
    }

    /** videos/ folder trong slug */
    public Path videosPath(String slug) {
        validateSlug(slug);
        return filmFolder(slug).resolve("videos");
    }

    /** hls root folder (inside videos) */
    public Path hlsRoot(String slug) {
        validateSlug(slug);
        return videosPath(slug).resolve("hls");
    }

    /** images/ folder */
    public Path imagesPath(String slug) {
        validateSlug(slug);
        return filmFolder(slug).resolve("images");
    }

    /** preview images folder */
    public Path previewPath(String slug) {
        validateSlug(slug);
        return imagesPath(slug).resolve("preview");
    }

    /** subtitles folder */
    public Path subtitlesPath(String slug) {
        validateSlug(slug);
        return filmFolder(slug).resolve("subtitles");
    }

    // ======== Avatar folders ========

    public Path avatarUserPath() {
        return getAvatarsPath().resolve("user");
    }

    public Path avatarActorPath() {
        return getAvatarsPath().resolve("actor");
    }
}
