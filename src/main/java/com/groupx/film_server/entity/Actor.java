package com.groupx.film_server.entity;

import com.groupx.film_server.enums.Sex;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.GenericGenerator;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "actors")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Actor {
    @Id
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    private UUID id;

    @Column(nullable = false)
    private String name;

    private String avatarURL;

    @Lob
    private String bio;

    private LocalDate birthday;

    private String nationality;

    @Enumerated(EnumType.STRING)
    private Sex sex;

    private Instant createdAt = Instant.now();

    private Instant updatedAt = Instant.now();

}
