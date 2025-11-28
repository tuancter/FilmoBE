package com.groupx.film_server.entity;

import com.groupx.film_server.enums.AgeRestriction;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.GenericGenerator;

import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "films", indexes = {
        @Index(name = "idx_films_slug", columnList = "slug", unique = true)
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Film {

    @Id
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    private UUID id;

    @Column(nullable = false)
    private String title;

    /**
     * Slug duy nhất cho film, không được phép update (immutable)
     */
    @Column(nullable = false, unique = true, updatable = false)
    private String slug;

    private String originalTitle;
    private String englishTitle;
    private String author;

    @Lob
    private String description;

    private String country;

    private LocalDate releaseDate;

    private boolean vip;

    private long viewCount = 0L;
    private long likeCount = 0L;

    private double imdbRating;

    @Enumerated(EnumType.STRING)
    private AgeRestriction ageRestriction = AgeRestriction.ALL;

    private Instant createdAt = Instant.now();
    private Instant updatedAt = Instant.now();

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "film_topics",
            joinColumns = @JoinColumn(name = "film_id"),
            inverseJoinColumns = @JoinColumn(name = "topic_id"))
    private Set<Topic> topics = new HashSet<>();

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "film_actors",
            joinColumns = @JoinColumn(name = "film_id"),
            inverseJoinColumns = @JoinColumn(name = "actor_id"))
    private Set<Actor> actors = new HashSet<>();
}
