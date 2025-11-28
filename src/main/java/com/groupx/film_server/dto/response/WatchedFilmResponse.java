package com.groupx.film_server.dto.response;

import lombok.Data;
import java.time.Instant;

@Data
public class WatchedFilmResponse {
    private FilmResponse film;
    private long watchedSecond;
    private double watchedPercent;
    private Instant watchedAt; // thời điểm xem gần nhất
}
