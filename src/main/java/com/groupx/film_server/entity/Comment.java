package com.groupx.film_server.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.GenericGenerator;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "comments")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Comment {
    @Id
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    private UUID id;

    @Column(nullable = false)
    private UUID filmId;

    @Column(nullable = false)
    private UUID userId;

    @Lob
    private String content;

    private UUID parentId;

    private long likeCount = 0L;

    private Instant createdAt = Instant.now();

    private Instant updatedAt = Instant.now();
}
