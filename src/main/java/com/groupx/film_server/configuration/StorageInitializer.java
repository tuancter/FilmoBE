package com.groupx.film_server.configuration;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.File;

/**
 * Khởi tạo thư mục lưu trữ tĩnh cho films và avatars.
 */
@Component
public class StorageInitializer {

    private static final Logger log = LoggerFactory.getLogger(StorageInitializer.class);

    @Value("${app.media.films-path}")
    private String filmsPath;

    @Value("${app.media.avatars-path}")
    private String avatarsPath;

    @PostConstruct
    public void init() {
        createDirIfNotExists(filmsPath);
        createDirIfNotExists(avatarsPath);
        createDirIfNotExists(avatarsPath + "/user");
        createDirIfNotExists(avatarsPath + "/actor");
    }

    private void createDirIfNotExists(String path) {
        File dir = new File(path);
        if (!dir.exists()) {
            if (dir.mkdirs()) {
                log.info("Đã tạo thư mục: {}", dir.getAbsolutePath());
            } else {
                throw new RuntimeException("Không thể tạo thư mục: " + path);
            }
        } else if (!dir.canWrite()) {
            throw new RuntimeException("Không có quyền ghi vào thư mục: " + path);
        } else {
            log.info("Thư mục đã tồn tại: {}", dir.getAbsolutePath());
        }
    }
}
