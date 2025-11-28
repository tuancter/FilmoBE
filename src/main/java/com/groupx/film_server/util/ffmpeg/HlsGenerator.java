package com.groupx.film_server.util.ffmpeg;

import com.groupx.film_server.exception.AppException;
import com.groupx.film_server.util.file.FileMetadataUtils;
import com.groupx.film_server.util.file.PathUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.nio.file.*;
import java.util.*;

/**
 * HlsGenerator - tạo các phân giải HLS từ video gốc
 * Không xử lý xóa dữ liệu cũ (UploadServiceImpl chịu trách nhiệm).
 */
@Component
public class HlsGenerator {

    private static final Logger log = LoggerFactory.getLogger(HlsGenerator.class);

    private final FFmpegUtils ffmpegUtils;
    private final PathUtils pathUtils;
    private final FileMetadataUtils metadataUtils;

    @Value("${app.ffmpeg.hls-qualities:480p,720p,1080p}")
    private String qualityList;

    public HlsGenerator(FFmpegUtils ffmpegUtils,
                        PathUtils pathUtils,
                        FileMetadataUtils metadataUtils) {
        this.ffmpegUtils = ffmpegUtils;
        this.pathUtils = pathUtils;
        this.metadataUtils = metadataUtils;
    }

    @SuppressWarnings("unchecked")
    public void generateHls(String slug) {
        Objects.requireNonNull(slug);

        Map<String, Object> meta = metadataUtils.readMetadata(slug);
        Map<String, Object> assets = (Map<String, Object>) meta.get("assets");
        if (assets == null)
            throw new AppException(HttpStatus.BAD_REQUEST, "Metadata thiếu assets");

        String videoRel = (String) assets.get("video");
        if (videoRel == null)
            throw new AppException(HttpStatus.BAD_REQUEST, "Không có video để sinh HLS");

        Path videoPath = pathUtils.filmFolder(slug).resolve(videoRel);
        if (!Files.exists(videoPath))
            throw new AppException(HttpStatus.BAD_REQUEST, "File video không tồn tại: " + videoPath);

        Path hlsRoot = pathUtils.hlsRoot(slug);
        try {
            Files.createDirectories(hlsRoot);
        } catch (Exception e) {
            throw new AppException(HttpStatus.INTERNAL_SERVER_ERROR, "Không thể tạo thư mục HLS", e);
        }

        FFProbeInfo info = ffmpegUtils.probe(videoPath.toString());
        int inputHeight = info.getHeight();

        log.info("[{}] Bắt đầu sinh HLS (input {}p)", slug, inputHeight);

        List<String> qualities = Arrays.asList(qualityList.split(","));
        List<String> variantLines = new ArrayList<>();

        // build list of variants to write into metadata (each variant: quality + path)
        List<Map<String, Object>> variants = new ArrayList<>();

        for (String q : qualities) {
            int height = Integer.parseInt(q.replace("p", ""));
            if (height > inputHeight) {
                log.info("[{}] Bỏ qua {} (cao hơn input)", slug, q);
                continue;
            }

            Path variantDir = hlsRoot.resolve(q);
            Path playlist = variantDir.resolve("index.m3u8");

            try {
                Files.createDirectories(variantDir);
            } catch (Exception e) {
                throw new AppException(HttpStatus.INTERNAL_SERVER_ERROR, "Không thể tạo thư mục HLS " + q, e);
            }

            List<String> cmd = List.of(
                    ffmpegUtils.ffmpegPath(),
                    "-i", videoPath.toString(),
                    "-vf", "scale=-2:" + height,
                    "-c:v", "h264",
                    "-profile:v", "main",
                    "-crf", "20",
                    "-sc_threshold", "0",
                    "-g", "48",
                    "-keyint_min", "48",
                    "-c:a", "aac",
                    "-ar", "48000",
                    "-b:a", "128k",
                    "-hls_time", "4",
                    "-hls_playlist_type", "vod",
                    "-hls_segment_filename", variantDir.resolve("segment_%03d.ts").toString(),
                    "-f", "hls",
                    playlist.toString()
            );

            ffmpegUtils.runCommand(cmd);

            variantLines.add("#EXT-X-STREAM-INF:BANDWIDTH=" + (height * 1000 * 4) + ",RESOLUTION=" + (height * 16 / 9) + "x" + height);
            variantLines.add(q + "/index.m3u8");

            // add variant entry for metadata
            Map<String, Object> variant = new LinkedHashMap<>();
            variant.put("quality", q);
            variant.put("path", q + "/index.m3u8");
            variants.add(variant);
        }

        if (variantLines.isEmpty())
            throw new AppException(HttpStatus.BAD_REQUEST, "Không sinh được HLS cho độ phân giải nào");

        Path master = hlsRoot.resolve("master.m3u8");
        try {
            Files.write(master, Arrays.asList("#EXTM3U", "#EXT-X-VERSION:3", ""));
            Files.write(master, variantLines, StandardOpenOption.APPEND);
        } catch (Exception e) {
            throw new AppException(HttpStatus.INTERNAL_SERVER_ERROR, "Không thể ghi master playlist", e);
        }

        // Build hls block compatible with FilmMetadataResponse (master + variants)
        Map<String, Object> hlsBlock = new LinkedHashMap<>();
        hlsBlock.put("master", "videos/hls/master.m3u8");
        hlsBlock.put("variants", variants);

        Map<String, Object> assetsPatch = new LinkedHashMap<>();
        assetsPatch.put("hls", hlsBlock);

        Map<String, Object> patch = new LinkedHashMap<>();
        patch.put("assets", assetsPatch);
        patch.put("hlsGenerated", true);

        metadataUtils.mergeMetadata(slug, patch);
        log.info("[{}] Sinh HLS hoàn tất ({} biến thể)", slug, variantLines.size() / 2);
    }
}
