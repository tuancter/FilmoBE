package com.groupx.film_server.mapper;

import com.groupx.film_server.dto.response.NotificationResponse;
import com.groupx.film_server.entity.Notification;
import org.mapstruct.*;

@Mapper(componentModel = "spring")
public interface NotificationMapper {
    @Mapping(source = "read", target = "isRead")
    NotificationResponse toResponse(Notification notification);
}
