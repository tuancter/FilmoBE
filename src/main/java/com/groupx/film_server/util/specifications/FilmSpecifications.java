package com.groupx.film_server.util.specifications;

import com.groupx.film_server.entity.Actor;
import com.groupx.film_server.entity.Film;
import com.groupx.film_server.entity.Topic;
import com.groupx.film_server.enums.AgeRestriction;
import jakarta.persistence.criteria.Join;
import org.springframework.data.jpa.domain.Specification;

import java.util.*;
import java.util.stream.Collectors;

public final class FilmSpecifications {

    private static List<String> splitValues(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        return Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
    }

    public static Specification<Film> keywordLike(String keyword) {
        return (root, query, cb) -> {
            if (keyword == null || keyword.isBlank()) return cb.conjunction();
            String like = "%" + keyword.toLowerCase() + "%";
            return cb.or(
                    cb.like(cb.lower(root.get("title").as(String.class)), like),
                    cb.like(cb.lower(root.get("country").as(String.class)), like),
                    // với description thì bỏ lower để tránh lỗi CLOB
                    cb.like(root.get("description").as(String.class), like)
            );
        };
    }


    public static Specification<Film> topicsIn(String topicIds) {
        List<UUID> ids = splitValues(topicIds).stream()
                .map(UUID::fromString)
                .toList();
        if (ids.isEmpty()) return (root, query, cb) -> cb.conjunction();
        return (root, query, cb) -> {
            Join<Film, Topic> join = root.join("topics");
            query.distinct(true);
            return join.get("id").in(ids);
        };
    }

    public static Specification<Film> actorsIn(String actorIds) {
        List<UUID> ids = splitValues(actorIds).stream()
                .map(UUID::fromString)
                .toList();
        if (ids.isEmpty()) return (root, query, cb) -> cb.conjunction();
        return (root, query, cb) -> {
            Join<Film, Actor> join = root.join("actors");
            query.distinct(true);
            return join.get("id").in(ids);
        };
    }

    public static Specification<Film> countriesIn(String countries) {
        List<String> list = splitValues(countries).stream()
                .map(String::toLowerCase)
                .toList();
        if (list.isEmpty()) return (root, query, cb) -> cb.conjunction();
        return (root, query, cb) -> cb.lower(root.get("country")).in(list);
    }

    public static Specification<Film> ageRestrictionEq(AgeRestriction ar) {
        if (ar == null) return (root, query, cb) -> cb.conjunction();
        return (root, query, cb) -> cb.equal(root.get("ageRestriction"), ar);
    }

    public static Specification<Film> releaseYearsIn(String years) {
        List<Integer> yearList = splitValues(years).stream()
                .map(y -> {
                    try { return Integer.parseInt(y); }
                    catch (NumberFormatException ignored) { return null; }
                })
                .filter(Objects::nonNull)
                .toList();
        if (yearList.isEmpty()) return (root, query, cb) -> cb.conjunction();

        return (root, query, cb) -> {
            var preds = yearList.stream()
                    .map(y -> cb.equal(cb.function("YEAR", Integer.class, root.get("releaseDate")), y))
                    .toArray(jakarta.persistence.criteria.Predicate[]::new);
            return cb.or(preds);
        };
    }
}
