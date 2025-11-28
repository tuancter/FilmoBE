package com.groupx.film_server.controller;

import com.groupx.film_server.dto.request.CommentCreateRequest;
import com.groupx.film_server.dto.request.CommentUpdateRequest;
import com.groupx.film_server.dto.response.ApiResponse;
import com.groupx.film_server.dto.response.CommentResponse;
import com.groupx.film_server.dto.response.PagedResponse;
import com.groupx.film_server.service.CommentService;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/comments")
public class CommentController {

    private final CommentService commentService;
    public CommentController(CommentService commentService) {
        this.commentService = commentService;
    }

    @PostMapping("/{filmId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CommentResponse>> addComment(@PathVariable UUID filmId,
                                                                   @AuthenticationPrincipal UUID currentUserId,
                                                                   @Valid @RequestBody CommentCreateRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Thêm bình luận thành công",
                commentService.addComment(filmId, currentUserId, req)));
    }

    @GetMapping("/{filmId}")
    public ResponseEntity<ApiResponse<PagedResponse<CommentResponse>>> getComments(
            @PathVariable UUID filmId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction) {

        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(ApiResponse.ok("Lấy bình luận thành công",
                commentService.getComments(filmId, pageable, sortBy, direction)));
    }

    @GetMapping("/{filmId}/tree")
    public ResponseEntity<ApiResponse<PagedResponse<CommentResponse>>> getCommentTree(
            @PathVariable UUID filmId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction) {

        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(ApiResponse.ok("Lấy cây bình luận thành công",
                commentService.getCommentTree(filmId, pageable, sortBy, direction)));
    }

    @PutMapping("/{commentId}")
    @PreAuthorize("@commentSecurity.isOwnerOrAdmin(authentication, #commentId)")
    public ResponseEntity<ApiResponse<CommentResponse>> updateComment(@PathVariable UUID commentId,
                                                                      @AuthenticationPrincipal UUID currentUserId,
                                                                      @Valid @RequestBody CommentUpdateRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Cập nhật bình luận thành công",
                commentService.updateComment(commentId, currentUserId, req)));
    }

    @DeleteMapping("/{commentId}")
    @PreAuthorize("@commentSecurity.isOwnerOrAdmin(authentication, #commentId)")
    public ResponseEntity<ApiResponse<Void>> deleteComment(@PathVariable UUID commentId) {
        commentService.deleteComment(commentId);
        return ResponseEntity.ok(ApiResponse.ok("Xóa bình luận thành công"));
    }

    @PostMapping("/{commentId}/like")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Void>> toggleLike(@PathVariable UUID commentId,
                                                        @AuthenticationPrincipal UUID currentUserId) {
        commentService.toggleLike(commentId, currentUserId);
        return ResponseEntity.ok(ApiResponse.ok("Cập nhật like thành công"));
    }
}
