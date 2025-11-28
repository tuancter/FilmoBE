package com.groupx.film_server.service;

import com.groupx.film_server.dto.request.CommentCreateRequest;
import com.groupx.film_server.dto.request.CommentUpdateRequest;
import com.groupx.film_server.dto.response.CommentResponse;
import com.groupx.film_server.dto.response.PagedResponse;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

public interface CommentService {
    CommentResponse addComment(UUID filmId, UUID userId, CommentCreateRequest req);
    CommentResponse updateComment(UUID commentId, UUID userId, CommentUpdateRequest req);
    void deleteComment(UUID commentId);

    PagedResponse<CommentResponse> getComments(UUID filmId, Pageable pageable, String sortBy, String direction);
    PagedResponse<CommentResponse> getCommentTree(UUID filmId, Pageable pageable, String sortBy, String direction);

    void toggleLike(UUID commentId, UUID userId);
}
