package com.groupx.film_server.service.impl;

import com.groupx.film_server.entity.SubscriptionPlan;
import com.groupx.film_server.entity.User;
import com.groupx.film_server.repository.SubscriptionPlanRepository;
import com.groupx.film_server.repository.UserRepository;
import com.groupx.film_server.service.StreamService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Service phục vụ luồng phát video HLS (m3u8) theo giới hạn gói subscription của user.
 *
 * Logic:
 * - Đọc file master.m3u8 gốc từ thư mục phim
 * - Lọc các chất lượng cao hơn mức tối đa được phép theo gói của user
 * - Chuẩn hóa lại đường dẫn tương đối thành tuyệt đối (để Tomcat serve được file HLS đúng)
 * - Trả lại nội dung file master.m3u8 mới (tạm thời không cache)
 */
@Service
public class StreamServiceImpl implements StreamService {

    @Value("${app.media.films-path}")
    private String filmsPath;

    @Value("${spring.mvc.static-path-pattern:/media/**}")
    private String staticPathPattern;

    private final UserRepository userRepository;
    private final SubscriptionPlanRepository planRepository;

    public StreamServiceImpl(UserRepository userRepository,
                             SubscriptionPlanRepository planRepository) {
        this.userRepository = userRepository;
        this.planRepository = planRepository;
    }

    @Override
    public String getFilteredMasterM3u8(String slug, UUID userId) throws IOException {
        Path masterPath = Path.of(filmsPath, slug, "videos/hls/master.m3u8");
        if (!Files.exists(masterPath)) {
            throw new IOException("Không tìm thấy file master.m3u8 cho phim: " + slug);
        }

        int maxQuality = getMaxAllowedQuality(userId);

        List<String> lines = Files.readAllLines(masterPath);
        List<String> filtered = filterM3u8ByQuality(lines, maxQuality, slug);

        return String.join("\n", filtered);
    }

    /**
     * Lọc nội dung master.m3u8, chỉ giữ lại các dòng có chất lượng <= maxQuality,
     * đồng thời chuyển path thành tuyệt đối theo đường dẫn tĩnh.
     */
    private List<String> filterM3u8ByQuality(List<String> lines, int maxQuality, String slug) {
        List<String> result = new ArrayList<>();

        String staticBasePath = resolveMediaBase(slug);

        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);

            if (line.startsWith("#EXT-X-STREAM-INF")) {
                if (i + 1 < lines.size()) {
                    String nextLine = lines.get(i + 1);
                    String quality = extractQualityFromPath(nextLine);

                    try {
                        int q = Integer.parseInt(quality.replace("p", ""));
                        if (q <= maxQuality) {
                            result.add(line);
                            // chuyển path thành tuyệt đối
                            String absolutePath = staticBasePath + "/" + nextLine.trim();
                            result.add(absolutePath);
                        }
                    } catch (NumberFormatException ignored) {}
                }
                i++; // bỏ qua dòng kế tiếp vì đã xử lý
            } else {
                result.add(line);
            }
        }

        return result;
    }

    /**
     * Trích xuất độ phân giải (480p, 720p, 1080p, ...) từ path.
     */
    private String extractQualityFromPath(String path) {
        if (path == null) return "480p";
        var matcher = Pattern.compile("(\\d{3,4}p)").matcher(path.toLowerCase());
        if (matcher.find()) return matcher.group(1);
        return "480p";
    }

    /**
     * Xác định mức chất lượng tối đa mà user được xem, dựa trên gói subscription hiện tại.
     */
    private int getMaxAllowedQuality(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy user"));

        SubscriptionPlan plan = planRepository.findByCodeAndActiveTrue(user.getCurrentPlan())
                .orElseGet(() -> planRepository.findByDefaultPlanTrue().orElse(null));

        if (plan == null) return 480;
        return (plan.getMaxQualityP() != null) ? plan.getMaxQualityP() : 480;
    }

    /**
     * Sinh đường dẫn tuyệt đối đến thư mục tĩnh của phim (theo cấu trúc Tomcat serve).
     * VD: /media/films/{slug}/videos/hls
     */
    private String resolveMediaBase(String slug) {
        // ví dụ: static-path-pattern = /media/**
        // => base = /media/films/{slug}/videos/hls
        String basePath = staticPathPattern
                .replace("/**", "")
                .replace("**", "");
        return basePath + "/films/" + slug + "/videos/hls";
    }
}
