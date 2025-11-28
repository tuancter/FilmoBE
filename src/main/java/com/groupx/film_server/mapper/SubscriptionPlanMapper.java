package com.groupx.film_server.mapper;

import com.groupx.film_server.dto.response.SubscriptionPlanResponse;
import com.groupx.film_server.entity.SubscriptionPlan;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface SubscriptionPlanMapper {
    SubscriptionPlanResponse toResponse(SubscriptionPlan plan);
}
