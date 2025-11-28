package com.groupx.film_server.repository;

import com.groupx.film_server.entity.CommentLike;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CommentLikeRepository extends JpaRepository<CommentLike, UUID> {
    Optional<CommentLike> findByCommentIdAndUserId(UUID commentId, UUID userId);
    boolean existsByCommentIdAndUserId(UUID commentId, UUID userId);

    void deleteAllByCommentIdIn(List<UUID> commentIds);
    void deleteAllByUserId(UUID userId);
    void deleteAllByCommentId(UUID commentId);
}
