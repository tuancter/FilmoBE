package com.groupx.film_server.mapper;

import com.groupx.film_server.dto.response.SubscriptionResponse;
import com.groupx.film_server.entity.UserSubscription;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface SubscriptionMapper {

    @Mapping(source = "plan.id", target = "planId")
    @Mapping(source = "plan.code", target = "planCode")
    @Mapping(source = "plan.name", target = "planName")
    SubscriptionResponse toResponse(UserSubscription subscription);
}
