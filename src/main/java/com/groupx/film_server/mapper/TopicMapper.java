package com.groupx.film_server.mapper;

import com.groupx.film_server.dto.response.TopicResponse;
import com.groupx.film_server.entity.Topic;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface TopicMapper {
    TopicResponse toResponse(Topic topic);
}
