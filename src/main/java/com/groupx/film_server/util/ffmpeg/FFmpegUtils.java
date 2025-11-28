package com.groupx.film_server.util.ffmpeg;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.groupx.film_server.exception.AppException;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * FFmpegUtils - gọi ffprobe/ffmpeg bằng ProcessBuilder.
 * Hỗ trợ probe video, chạy command, validate path khi khởi động.
 */
@Component
public class FFmpegUtils {

    private static final Logger log = LoggerFactory.getLogger(FFmpegUtils.class);
    private final ObjectMapper mapper = new ObjectMapper();

    @Value("${app.ffmpeg.path:ffmpeg}")
    private String ffmpegCmd;

    @Value("${app.ffprobe.path:ffprobe}")
    private String ffprobeCmd;

    // --------------------------------------------
    // Validate Paths on Startup
    // --------------------------------------------
    @PostConstruct
    public void validatePaths() {
        try {
            if (!isExecutable(ffmpegCmd)) {
                throw new IllegalStateException("FFmpeg không khả dụng tại: " + ffmpegCmd);
            }
            if (!isExecutable(ffprobeCmd)) {
                throw new IllegalStateException("FFprobe không khả dụng tại: " + ffprobeCmd);
            }
            log.info("FFmpeg path OK: {}", ffmpegCmd);
            log.info("FFprobe path OK: {}", ffprobeCmd);
        } catch (Exception e) {
            log.error("Lỗi khi xác thực FFmpeg/FFprobe path: {}", e.getMessage());
            throw new AppException(HttpStatus.INTERNAL_SERVER_ERROR, "FFmpeg/FFprobe không khả dụng: " + e.getMessage());
        }
    }

    private boolean isExecutable(String path) {
        try {
            Path p = Path.of(path);
            // nếu là path tuyệt đối, kiểm tra file tồn tại + có quyền execute
            if (p.isAbsolute() && Files.exists(p)) {
                return Files.isExecutable(p);
            }
            // nếu là lệnh (trong PATH), thử chạy version check
            ProcessBuilder pb = new ProcessBuilder(path, "-version");
            pb.redirectErrorStream(true);
            Process process = pb.start();
            int code = process.waitFor();
            return code == 0;
        } catch (Exception e) {
            return false;
        }
    }

    // --------------------------------------------
    // Public getters để class khác dùng
    // --------------------------------------------
    public String ffmpegPath() {
        return ffmpegCmd;
    }

    public String ffprobePath() {
        return ffprobeCmd;
    }

    // --------------------------------------------
    // PROBE VIDEO
    // --------------------------------------------
    public FFProbeInfo probe(String videoPath) {
        List<String> cmd = new ArrayList<>();
        cmd.add(ffprobeCmd);
        cmd.add("-v");
        cmd.add("quiet");
        cmd.add("-print_format");
        cmd.add("json");
        cmd.add("-show_streams");
        cmd.add("-show_format");
        cmd.add(videoPath);

        String out = run(cmd);
        try {
            JsonNode root = mapper.readTree(out);
            double duration = 0.0;
            JsonNode format = root.path("format");
            if (format.has("duration")) duration = format.path("duration").asDouble(0.0);

            int width = 0;
            int height = 0;
            JsonNode streams = root.path("streams");
            if (streams.isArray()) {
                for (JsonNode s : streams) {
                    if ("video".equals(s.path("codec_type").asText())) {
                        width = s.path("width").asInt(0);
                        height = s.path("height").asInt(0);
                        break;
                    }
                }
            }

            String quality = estimateQuality(height);
            return new FFProbeInfo(duration, width, height, quality);

        } catch (Exception e) {
            log.error("Lỗi parse ffprobe output", e);
            throw new AppException(HttpStatus.INTERNAL_SERVER_ERROR, "Không thể đọc thông tin video bằng ffprobe");
        }
    }

    private String estimateQuality(int height) {
        if (height >= 1080) return "1080p";
        if (height >= 720) return "720p";
        if (height >= 480) return "480p";
        if (height >= 360) return "360p";
        if (height >= 240) return "240p";
        return "144p";
    }

    // --------------------------------------------
    // RUN COMMAND
    // --------------------------------------------
    private String run(List<String> command) {
        try {
            ProcessBuilder pb = new ProcessBuilder(command);
            pb.redirectErrorStream(true);
            Process p = pb.start();

            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {

                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) {
                    sb.append(line).append("\n");
                }
                int exit = p.waitFor();
                if (exit != 0) {
                    String out = sb.toString();
                    log.error("Command {} returned {}: {}", command, exit, out);
                    throw new AppException(HttpStatus.INTERNAL_SERVER_ERROR, "FFmpeg/FFprobe command failed");
                }
                return sb.toString();
            }
        } catch (AppException ae) {
            throw ae;
        } catch (Exception e) {
            log.error("Lỗi chạy ffmpeg/ffprobe", e);
            throw new AppException(HttpStatus.INTERNAL_SERVER_ERROR, "Lỗi khi chạy ffmpeg/ffprobe", e);
        }
    }

    /**
     * Thực thi command ffmpeg (dùng khi cần) và trả về output (stdout+stderr)
     */
    public String runCommand(List<String> cmd) {
        return run(cmd);
    }
}
