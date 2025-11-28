package com.groupx.film_server.util.ffmpeg;

import com.groupx.film_server.exception.AppException;
import com.groupx.film_server.util.file.FileMetadataUtils;
import com.groupx.film_server.util.file.PathUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.io.BufferedWriter;
import java.io.FileWriter;
import java.nio.file.*;
import java.util.*;

/**
 * PreviewGenerator - sinh sprite preview (1 ảnh chứa nhiều frame) và file VTT tương ứng.
 *
 * Strategy:
 *  - Trích mẫu frame với fps = 1 / intervalSeconds, tối đa previewMaxFrames.
 *  - Dùng filter "scale=WIDTH:-1,fps=...,tile=COLSxROWS" để tạo 1 sprite duy nhất.
 *  - Sinh preview.vtt, mỗi cue trỏ tới sprite#xywh=x,y,w,h.
 *
 * Lưu ý:
 *  - Không xóa preview cũ ở đây (logic xóa/clean đã đẩy sang UploadServiceImpl).
 *  - Nếu file sprite/vtt đã tồn tại sẽ được ghi đè.
 *  - Cấu hình có thể tuỳ chỉnh qua application.properties.
 */
@Component
public class PreviewGenerator {

    private static final Logger log = LoggerFactory.getLogger(PreviewGenerator.class);

    private final FFmpegUtils ffmpegUtils;
    private final PathUtils pathUtils;
    private final FileMetadataUtils metadataUtils;

    @Value("${app.ffmpeg.preview-interval-seconds:10}")
    private int intervalSeconds;

    @Value("${app.ffmpeg.preview-width:320}")
    private int previewWidth;

    @Value("${app.ffmpeg.preview-max-frames:100}")
    private int maxFrames;

    @Value("${app.ffmpeg.preview-columns:10}")
    private int columns;

    @Value("${app.ffmpeg.preview-tile-margin:0}")
    private int tileMargin;

    @Value("${app.ffmpeg.preview-format:webp}")
    private String previewFormat;

    @Value("${app.ffmpeg.preview-quality:80}")
    private int previewQuality;

    public PreviewGenerator(FFmpegUtils ffmpegUtils,
                            PathUtils pathUtils,
                            FileMetadataUtils metadataUtils) {
        this.ffmpegUtils = ffmpegUtils;
        this.pathUtils = pathUtils;
        this.metadataUtils = metadataUtils;
    }

    @SuppressWarnings("unchecked")
    public void generatePreview(String slug) {
        Objects.requireNonNull(slug);

        Map<String, Object> meta = metadataUtils.readMetadata(slug);
        Map<String, Object> assets = (Map<String, Object>) (meta != null ? meta.get("assets") : null);
        if (assets == null) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Metadata thiếu assets");
        }

        String videoRel = (String) assets.get("video");
        if (videoRel == null) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Không có video để sinh preview");
        }

        Path videoPath = pathUtils.filmFolder(slug).resolve(videoRel);
        if (!Files.exists(videoPath)) {
            throw new AppException(HttpStatus.BAD_REQUEST, "File video không tồn tại: " + videoPath);
        }

        Path previewDir = pathUtils.previewPath(slug);

        // Prepare preview dir (create if not exists)
        try {
            if (!Files.exists(previewDir)) {
                Files.createDirectories(previewDir);
            }
        } catch (Exception e) {
            throw new AppException(HttpStatus.INTERNAL_SERVER_ERROR, "Không thể chuẩn bị thư mục preview", e);
        }

        log.info("[{}] Bắt đầu sinh sprite preview...", slug);

        // Probe to get duration and original dimensions
        FFProbeInfo info = ffmpegUtils.probe(videoPath.toString());
        double duration = Math.max(1.0, info.getDurationSeconds());
        int originalWidth = info.getWidth();
        int originalHeight = info.getHeight();
        if (originalWidth <= 0 || originalHeight <= 0) {
            // fallback to safe default ratio
            originalWidth = previewWidth;
            originalHeight = (int) Math.ceil(previewWidth * 9.0 / 16.0);
        }

        // Determine number of frames to sample
        int requestedFrames = (int) Math.max(1, Math.ceil(duration / Math.max(1, intervalSeconds)));
        int frameCount = Math.min(maxFrames, requestedFrames);

        // compute rows based on columns
        int cols = Math.max(1, columns);
        int rows = (int) Math.ceil(frameCount / (double) cols);

        // compute scaled frame height preserving aspect ratio:
        int frameWidth = previewWidth;
        int frameHeight = (int) Math.round((double) frameWidth * originalHeight / Math.max(1, originalWidth));

        // output filenames
        String spriteFileName = "sprite." + previewFormat;
        String vttFileName = "preview.vtt";
        Path spritePath = previewDir.resolve(spriteFileName);
        Path vttPath = previewDir.resolve(vttFileName);

        // Remove existing sprite/vtt (we will overwrite)
        try {
            Files.deleteIfExists(spritePath);
            Files.deleteIfExists(vttPath);
        } catch (Exception e) {
            // log but continue (not fatal)
            log.warn("[{}] Không xóa được file preview cũ: {}", slug, e.getMessage());
        }

        // Build FFmpeg command
        // Use single-pass: fps -> scale -> tile
        // Example: ffmpeg -y -i input.mp4 -vf "fps=1/INTERVAL,scale=WIDTH:-1,tile=COLSxROWS" -frames:v 1 -q:v QUALITY sprite.webp
        List<String> cmd = new ArrayList<>();
        cmd.add(ffmpegUtils.ffmpegPath());
        cmd.add("-y");
        cmd.add("-i");
        cmd.add(videoPath.toString());

        String filter = String.format(Locale.ROOT, "fps=1/%d,scale=%d:-1,tile=%dx%d", intervalSeconds, frameWidth, cols, rows);
        cmd.add("-vf");
        cmd.add(filter);

        // generate single image
        cmd.add("-frames:v");
        cmd.add("1");

        // quality handling: translate previewQuality into -q:v (lower better for some encoders),
        // but for webp we can use -q:v scale 0-100; keep using -q:v.
        cmd.add("-q:v");
        cmd.add(String.valueOf(Math.max(2, Math.min(100, previewQuality))));

        cmd.add(spritePath.toString());

        // run ffmpeg
        try {
            ffmpegUtils.runCommand(cmd);
        } catch (AppException ae) {
            // rethrow AppException as-is
            throw ae;
        } catch (Exception e) {
            log.error("[{}] FFmpeg generate sprite failed: {}", slug, e.getMessage(), e);
            throw new AppException(HttpStatus.INTERNAL_SERVER_ERROR, "FFmpeg generate sprite failed", e);
        }

        // After sprite created, we must ensure it exists
        if (!Files.exists(spritePath)) {
            throw new AppException(HttpStatus.INTERNAL_SERVER_ERROR, "Không tạo được sprite preview");
        }

        // Build VTT file: each cue -> sprite#xywh=x,y,w,h
        try (BufferedWriter bw = new BufferedWriter(new FileWriter(vttPath.toFile(), false))) {
            bw.write("WEBVTT\n\n");

            for (int i = 0; i < frameCount; i++) {
                long startSec = i * (long) intervalSeconds;
                long endSec = Math.min((long) Math.ceil(duration), (i + 1L) * (long) intervalSeconds);

                String startTs = formatTimestamp(startSec);
                String endTs = formatTimestamp(endSec);

                int colIndex = i % cols;
                int rowIndex = i / cols;

                int x = colIndex * (frameWidth + tileMargin);
                int y = rowIndex * (frameHeight + tileMargin);

                // Use filename only (relative to previewDir in metadata); frontend will resolve /media/...
                String cueImage = spriteFileName + "#xywh=" + x + "," + y + "," + frameWidth + "," + frameHeight;

                bw.write(startTs + " --> " + endTs + "\n");
                bw.write(cueImage + "\n\n");
            }
        } catch (Exception e) {
            log.error("[{}] Lỗi khi viết preview.vtt: {}", slug, e.getMessage(), e);
            throw new AppException(HttpStatus.INTERNAL_SERVER_ERROR, "Lỗi khi tạo preview.vtt", e);
        }

        // Update metadata atomically: set preview.path and preview.vtt, set previewGenerated=true
        try {
            Map<String, Object> previewBlock = new LinkedHashMap<>();
            previewBlock.put("path", "images/preview/" + spriteFileName);
            previewBlock.put("vtt", "images/preview/" + vttFileName);

            Map<String, Object> assetsPatch = new LinkedHashMap<>();
            assetsPatch.put("preview", previewBlock);

            Map<String, Object> patch = new LinkedHashMap<>();
            patch.put("assets", assetsPatch);
            patch.put("previewGenerated", true);

            metadataUtils.mergeMetadata(slug, patch);
        } catch (Exception e) {
            log.error("[{}] Lỗi khi cập nhật metadata sau khi sinh preview: {}", slug, e.getMessage(), e);
            throw new AppException(HttpStatus.INTERNAL_SERVER_ERROR, "Lỗi khi cập nhật metadata preview", e);
        }

        log.info("[{}] Sinh sprite preview hoàn tất (frames={}, cols={}, rows={}, frameSize={}x{})",
                slug, frameCount, cols, rows, frameWidth, frameHeight);
    }

    private String formatTimestamp(long seconds) {
        long h = seconds / 3600;
        long m = (seconds % 3600) / 60;
        long s = seconds % 60;
        return String.format("%02d:%02d:%02d.000", h, m, s);
    }
}
