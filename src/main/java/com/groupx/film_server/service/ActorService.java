package com.groupx.film_server.service;

import com.groupx.film_server.dto.request.ActorRequest;
import com.groupx.film_server.dto.response.ActorResponse;
import com.groupx.film_server.dto.response.PagedResponse;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface ActorService {
    ActorResponse create(ActorRequest req);
    ActorResponse update(UUID id, ActorRequest req);
    void delete(UUID id);
    ActorResponse getById(UUID id);
    PagedResponse<ActorResponse> getAll(String keyword, Pageable pageable);
}
