package com.groupx.film_server.service;

import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

/**
 * UploadService - xử lý upload avatar, film, thumbnail, poster, subtitle.
 *
 * Lưu ý:
 * - uploadAvatar trả về path (String) để lưu vào CSDL.
 * - uploadFilm giữ nguyên trả về slug (String).
 * - uploadThumbnail / uploadPoster / uploadSubtitle trả về path tính từ slug
 *   (không bao gồm slug) — chính là path được lưu vào metadata.json.
 * - deleteSubtitle không trả data.
 */
public interface UploadService {
    String uploadAvatar(MultipartFile file, String type, UUID id);
    String uploadFilm(MultipartFile file, String title, String slug);
    String uploadThumbnail(MultipartFile file, String slug);
    String uploadPoster(MultipartFile file, String slug);
    String uploadSubtitle(MultipartFile file, String slug, String lang);
    void deleteSubtitle(String slug, String lang);
}
