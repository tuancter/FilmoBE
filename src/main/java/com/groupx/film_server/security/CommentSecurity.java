package com.groupx.film_server.security;

import com.groupx.film_server.repository.CommentRepository;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component("commentSecurity")
public class CommentSecurity {

    private final CommentRepository commentRepository;

    public CommentSecurity(CommentRepository commentRepository) {
        this.commentRepository = commentRepository;
    }

    public boolean isOwnerOrAdmin(Authentication authentication, UUID commentId) {
        if (authentication == null || !authentication.isAuthenticated()) return false;

        boolean isAdmin = authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        if (isAdmin) return true;

        UUID currentUserId = (UUID) authentication.getPrincipal();
        return commentRepository.findById(commentId)
                .map(c -> c.getUserId().equals(currentUserId))
                .orElse(false);
    }
}
