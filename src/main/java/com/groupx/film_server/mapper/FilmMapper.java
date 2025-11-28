package com.groupx.film_server.mapper;

import com.groupx.film_server.dto.response.ActorResponse;
import com.groupx.film_server.dto.response.FilmResponse;
import com.groupx.film_server.dto.response.TopicResponse;
import com.groupx.film_server.entity.Actor;
import com.groupx.film_server.entity.Film;
import com.groupx.film_server.entity.Topic;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Mapper(componentModel = "spring")
public interface FilmMapper {

    @Mapping(target = "topics", source = "topics", qualifiedByName = "mapTopics")
    @Mapping(target = "actors", source = "actors", qualifiedByName = "mapActors")
    @Mapping(target = "metadata", ignore = true) // metadata set thủ công trong service
    FilmResponse toResponse(Film film);

    @Named("mapTopics")
    default List<TopicResponse> mapTopics(Set<Topic> topics) {
        if (topics == null || topics.isEmpty()) return List.of();
        return topics.stream()
                .sorted(Comparator.comparing(Topic::getName, Comparator.nullsLast(String::compareToIgnoreCase)))
                .map(t -> {
                    TopicResponse r = new TopicResponse();
                    r.setId(t.getId());
                    r.setName(t.getName());
                    r.setDescription(t.getDescription());
                    r.setCreatedAt(t.getCreatedAt());
                    r.setUpdatedAt(t.getUpdatedAt());
                    return r;
                })
                .collect(Collectors.toList());
    }

    @Named("mapActors")
    default List<ActorResponse> mapActors(Set<Actor> actors) {
        if (actors == null || actors.isEmpty()) return List.of();
        return actors.stream()
                .sorted(Comparator.comparing(Actor::getName, Comparator.nullsLast(String::compareToIgnoreCase)))
                .map(a -> {
                    ActorResponse r = new ActorResponse();
                    r.setId(a.getId());
                    r.setName(a.getName());
                    r.setAvatarURL(a.getAvatarURL());
                    r.setBio(a.getBio());
                    r.setBirthday(a.getBirthday());
                    r.setNationality(a.getNationality());
                    r.setSex(a.getSex() != null ? a.getSex().name() : null);
                    r.setCreatedAt(a.getCreatedAt());
                    r.setUpdatedAt(a.getUpdatedAt());
                    return r;
                })
                .collect(Collectors.toList());
    }
}
