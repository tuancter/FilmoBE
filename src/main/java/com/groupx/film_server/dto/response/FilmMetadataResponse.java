package com.groupx.film_server.dto.response;

import lombok.Data;

import java.time.Instant;
import java.util.List;

@Data
public class FilmMetadataResponse {

    private String slug;
    private Long duration;
    private String quality;
    private boolean previewGenerated;
    private boolean hlsGenerated;

    private Assets assets;
    private Instant createdAt;
    private Instant updatedAt;

    @Data
    public static class Assets {
        private String video;
        private Hls hls;
        private String poster;
        private String thumbnail;
        private Preview preview;
        private List<Subtitle> subtitles;
    }

    @Data
    public static class Hls {
        private String master;
        private List<Variant> variants;
    }

    @Data
    public static class Variant {
        private String quality;
        private String path;
    }

    @Data
    public static class Preview {
        private String path;
        private String vtt;
    }

    @Data
    public static class Subtitle {
        private String lang;
        private String path;
    }
}
