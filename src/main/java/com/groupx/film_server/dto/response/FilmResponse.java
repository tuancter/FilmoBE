package com.groupx.film_server.dto.response;

import com.groupx.film_server.enums.AgeRestriction;
import lombok.Data;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Data
public class FilmResponse {
    private UUID id;
    private String slug;
    private String title;
    private String originalTitle;
    private String englishTitle;
    private String author;
    private String description;
    private String country;
    private LocalDate releaseDate;
    private boolean vip;
    private long viewCount;
    private long likeCount;
    private double imdbRating;
    private AgeRestriction ageRestriction;
    private Instant createdAt;
    private Instant updatedAt;

    private List<TopicResponse> topics;
    private List<ActorResponse> actors;

    private boolean isLiked;

    // metadata (merge từ metadata.json)
    private FilmMetadataResponse metadata;
}
