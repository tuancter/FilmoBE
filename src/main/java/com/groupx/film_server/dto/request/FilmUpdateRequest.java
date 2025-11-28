package com.groupx.film_server.dto.request;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.groupx.film_server.enums.AgeRestriction;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * FilmUpdateRequest - cho phép cập nhật thông tin metadata của phim.
 * Trường slug là immutable (không cho phép sửa).
 */
@Data
public class FilmUpdateRequest {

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
