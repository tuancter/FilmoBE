package com.groupx.film_server.util.file;

import com.groupx.film_server.exception.AppException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

public class FileUtil {

    private static final Logger log = LoggerFactory.getLogger(FileUtil.class);

    // ======== FILE OPERATIONS ========

    public static void saveFile(File dest, MultipartFile file, boolean overwrite) {
        if (file.isEmpty()) {
            throw new AppException(HttpStatus.BAD_REQUEST, "File tải lên bị trống");
        }

        if (dest.exists()) {
            if (!overwrite) {
                throw new AppException(HttpStatus.CONFLICT, "File đã tồn tại: " + dest.getName());
            }
            if (!dest.delete()) {
                throw new AppException(HttpStatus.INTERNAL_SERVER_ERROR, "Không thể ghi đè file: " + dest.getName());
            }
        }

        try {
            file.transferTo(dest);
            log.info("Đã lưu file: {}", dest.getAbsolutePath());
        } catch (IOException e) {
            log.error("Lỗi khi lưu file vào: {}", dest.getAbsolutePath(), e);
            throw new AppException(HttpStatus.INTERNAL_SERVER_ERROR, "Không thể lưu file", e);
        }
    }

    public static boolean deleteFile(String path) {
        File f = new File(path);
        return f.exists() && f.delete();
    }

    public static void ensureDir(String dirPath) {
        File dir = new File(dirPath);
        if (!dir.exists() && !dir.mkdirs()) {
            throw new AppException(HttpStatus.INTERNAL_SERVER_ERROR, "Không thể tạo thư mục: " + dirPath);
        }
    }

    // ======== FILENAME HELPERS ========

    public static String normalizeFilename(String input) {
        String nowhitespace = input.trim().replaceAll("\\s+", "-");
        String normalized = Normalizer.normalize(nowhitespace, Normalizer.Form.NFD);
        return Pattern.compile("[^a-zA-Z0-9\\-]").matcher(normalized).replaceAll("").toLowerCase(Locale.ROOT);
    }

    public static String getExtension(String filename) {
        int idx = filename.lastIndexOf('.');
        return (idx > 0) ? filename.substring(idx + 1).toLowerCase(Locale.ROOT) : "";
    }

    public static String removeExtension(String filename) {
        int idx = filename.lastIndexOf('.');
        return (idx > 0) ? filename.substring(0, idx) : filename;
    }

    public static void validateExtension(String filename, String... allowed) {
        String ext = getExtension(filename);
        for (String e : allowed) {
            if (e.equalsIgnoreCase(ext)) return;
        }
        throw new AppException(HttpStatus.BAD_REQUEST, "Định dạng file không hợp lệ: ." + ext);
    }
}
