package com.groupx.film_server.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.GenericGenerator;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "film_views")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FilmView {
    @Id
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    private UUID id;

    private UUID filmId;

    private UUID userId;

    private String ipAddress;

    private long lastViewSecond;

    private Instant createdAt = Instant.now();

    private Instant updatedAt = Instant.now();
}
