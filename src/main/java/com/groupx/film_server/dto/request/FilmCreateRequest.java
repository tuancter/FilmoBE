package com.groupx.film_server.dto.request;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.groupx.film_server.enums.AgeRestriction;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * FilmCreateRequest - dữ liệu khi tạo phim mới.
 * Slug sinh tự động từ title (bằng FileMetadataUtils.generateSlug)
 * Metadata mặc định được khởi tạo trong FileMetadataUtils.ensureMetadataExists
 */
@Data
public class FilmCreateRequest {

    @NotBlank(message = "Tên phim không được để trống")
    private String title;

    private String originalTitle;
    private String englishTitle;
    private String author;
    private String description;
    private String country;

    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd")
    private LocalDate releaseDate;

    private Boolean vip;
    private Double imdbRating;
    private AgeRestriction ageRestriction;

    private List<UUID> topicIds;
    private List<UUID> actorIds;
}
