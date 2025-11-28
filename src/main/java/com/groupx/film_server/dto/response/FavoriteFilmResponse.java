package com.groupx.film_server.dto.response;

import lombok.Data;

import java.time.Instant;

@Data
public class FavoriteFilmResponse {
    private FilmResponse film;
    private Instant favoritedAt;
}
