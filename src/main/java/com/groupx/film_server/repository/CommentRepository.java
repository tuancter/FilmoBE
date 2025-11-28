package com.groupx.film_server.repository;

import com.groupx.film_server.entity.Comment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CommentRepository extends JpaRepository<Comment, UUID> {
    Page<Comment> findByFilmIdAndParentIdIsNull(UUID filmId, Pageable pageable);
    List<Comment> findByFilmId(UUID filmId);
    List<Comment> findByParentId(UUID parentId);

    void deleteAllByUserId(UUID userId);
    void deleteAllByFilmId(UUID filmId);
}
