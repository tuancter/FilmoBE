package com.groupx.film_server.mapper;

import com.groupx.film_server.dto.response.ActorResponse;
import com.groupx.film_server.entity.Actor;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface ActorMapper {
    ActorResponse toResponse(Actor actor);
}
