package com.groupx.film_server.service;

import com.groupx.film_server.dto.request.TopicRequest;
import com.groupx.film_server.dto.response.PagedResponse;
import com.groupx.film_server.dto.response.TopicResponse;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface TopicService {
    TopicResponse create(TopicRequest req);
    TopicResponse update(UUID id, TopicRequest req);
    void delete(UUID id);
    TopicResponse getById(UUID id);
    PagedResponse<TopicResponse> getAll(String keyword, String sortBy, String direction, Pageable pageable);
}
