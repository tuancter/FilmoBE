package com.groupx.film_server.controller;

import com.groupx.film_server.dto.response.ApiResponse;
import com.groupx.film_server.service.UploadService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

/**
 * UploadController - Các endpoint xử lý upload file (avatar, film, thumbnail, poster, subtitle...).
 *
 * Lưu ý:
 * - Phương thức uploadFilm trả về slug để frontend tiếp tục flow create-first / upload-first.
 * - Controller không thực hiện logging, logic và validation nặng do service đảm nhiệm.
 */
@RestController
@RequestMapping("/api/upload")
public class UploadController {

    private final UploadService uploadService;

    public UploadController(UploadService uploadService) {
        this.uploadService = uploadService;
    }

    // ======== UPLOAD AVATAR ========
    @PostMapping("/avatar")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<String>> uploadAvatar(
            @RequestParam("file") MultipartFile file,
            @RequestParam("type") String type,
            @RequestParam("id") UUID id
    ) {
        String avatarPath = uploadService.uploadAvatar(file, type, id);
        return ResponseEntity.ok(ApiResponse.ok("Tải avatar thành công", avatarPath));
    }

    // ======== UPLOAD FILM ========
    /**
     * Upload video phim.
     * - Nếu slug == null → upload-first flow (sinh slug tự động).
     * - Đảm bảo metadata.json tồn tại, lưu original.mp4, probe, cập nhật metadata.json,
     *   trigger preview & HLS async.
     * - Trả về slug để frontend gọi tiếp createFilm / updateFilm.
     */
    @PostMapping("/film")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<String>> uploadFilm(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "title", required = false) String title,
            @RequestParam(value = "slug", required = false) String slug
    ) {
        String resultSlug = uploadService.uploadFilm(file, title, slug);
        // trả về slug dưới trường data
        return ResponseEntity.ok(ApiResponse.ok("Tải phim thành công", resultSlug));
    }

    // ======== UPLOAD THUMBNAIL ========
    @PostMapping("/thumbnail")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<String>> uploadThumbnail(
            @RequestParam("file") MultipartFile file,
            @RequestParam("slug") String slug
    ) {
        String path = uploadService.uploadThumbnail(file, slug);
        return ResponseEntity.ok(ApiResponse.ok("Tải thumbnail thành công", path));
    }

    // ======== UPLOAD POSTER ========
    @PostMapping("/poster")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<String>> uploadPoster(
            @RequestParam("file") MultipartFile file,
            @RequestParam("slug") String slug
    ) {
        String path = uploadService.uploadPoster(file, slug);
        return ResponseEntity.ok(ApiResponse.ok("Tải poster thành công", path));
    }

    // ======== UPLOAD SUBTITLE ========
    @PostMapping("/subtitle")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<String>> uploadSubtitle(
            @RequestParam("file") MultipartFile file,
            @RequestParam("slug") String slug,
            @RequestParam("lang") String lang
    ) {
        String path = uploadService.uploadSubtitle(file, slug, lang);
        return ResponseEntity.ok(ApiResponse.ok("Tải subtitle thành công", path));
    }

    // ======== DELETE SUBTITLE ========
    @DeleteMapping("/subtitle")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> deleteSubtitle(
            @RequestParam("slug") String slug,
            @RequestParam("lang") String lang
    ) {
        uploadService.deleteSubtitle(slug, lang);
        return ResponseEntity.ok(ApiResponse.ok("Xóa subtitle thành công"));
    }
}
