package com.groupx.film_server.service.impl;

import com.groupx.film_server.dto.request.CommentCreateRequest;
import com.groupx.film_server.dto.request.CommentUpdateRequest;
import com.groupx.film_server.dto.response.CommentResponse;
import com.groupx.film_server.dto.response.PagedResponse;
import com.groupx.film_server.entity.Comment;
import com.groupx.film_server.entity.CommentLike;
import com.groupx.film_server.entity.User;
import com.groupx.film_server.mapper.CommentMapper;
import com.groupx.film_server.mapper.UserMapper;
import com.groupx.film_server.repository.CommentLikeRepository;
import com.groupx.film_server.repository.CommentRepository;
import com.groupx.film_server.repository.FilmRepository;
import com.groupx.film_server.repository.UserRepository;
import com.groupx.film_server.service.CommentService;
import jakarta.persistence.EntityNotFoundException;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.*;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class CommentServiceImpl implements CommentService {

    private final CommentRepository commentRepository;
    private final CommentLikeRepository commentLikeRepository;
    private final FilmRepository filmRepository;
    private final UserRepository userRepository;
    private final CommentMapper commentMapper;
    private final UserMapper userMapper;

    public CommentServiceImpl(CommentRepository commentRepository,
                              CommentLikeRepository commentLikeRepository,
                              FilmRepository filmRepository,
                              UserRepository userRepository,
                              CommentMapper commentMapper,
                              UserMapper userMapper) {
        this.commentRepository = commentRepository;
        this.commentLikeRepository = commentLikeRepository;
        this.filmRepository = filmRepository;
        this.userRepository = userRepository;
        this.commentMapper = commentMapper;
        this.userMapper = userMapper;
    }


    @Override
    public CommentResponse addComment(UUID filmId, UUID userId, CommentCreateRequest req) {
        filmRepository.findById(filmId)
                .orElseThrow(() -> new EntityNotFoundException("Phim không tồn tại"));

        Comment c = Comment.builder()
                .filmId(filmId)
                .userId(userId)
                .content(req.getContent())
                .parentId(req.getParentId())
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .likeCount(0L)
                .build();

        commentRepository.save(c);
        CommentResponse res = commentMapper.toResponse(c);
        res.setUser(userMapper.toResponse(userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("User không tồn tại"))));

        setFlags(res, userId);
        return res;
    }

    @Override
    public CommentResponse updateComment(UUID commentId, UUID userId, CommentUpdateRequest req) {
        Comment c = commentRepository.findById(commentId)
                .orElseThrow(() -> new EntityNotFoundException("Comment không tồn tại"));
        c.setContent(req.getContent());
        c.setUpdatedAt(Instant.now());
        commentRepository.save(c);

        CommentResponse res = commentMapper.toResponse(c);
        res.setUser(userMapper.toResponse(userRepository.findById(c.getUserId())
                .orElseThrow(() -> new EntityNotFoundException("User không tồn tại"))));

        setFlags(res, userId);
        return res;
    }

    @Override
    @Transactional
    public void deleteComment(UUID commentId) {
        Comment c = commentRepository.findById(commentId)
                .orElseThrow(() -> new EntityNotFoundException("Comment không tồn tại"));
        deleteRecursive(c.getId());
    }

    private void deleteRecursive(UUID commentId) {
        List<Comment> children = commentRepository.findByParentId(commentId);
        for (Comment child : children) {
            deleteRecursive(child.getId());
        }
        commentLikeRepository.deleteAllByCommentId(commentId);
        commentRepository.deleteById(commentId);
    }


    @Override
    public PagedResponse<CommentResponse> getComments(UUID filmId, Pageable pageable, String sortBy, String direction) {
        Sort.Direction dir = "asc".equalsIgnoreCase(direction) ? Sort.Direction.ASC : Sort.Direction.DESC;
        Sort sort = Sort.by(dir, (sortBy == null || sortBy.isBlank()) ? "createdAt" : sortBy);
        Pageable p = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort);

        UUID currentUserId = getCurrentUserId();
        Page<Comment> page = commentRepository.findByFilmIdAndParentIdIsNull(filmId, p);
        List<CommentResponse> content = page.getContent().stream().map(c -> {
            CommentResponse r = commentMapper.toResponse(c);
            r.setUser(userMapper.toResponse(userRepository.findById(c.getUserId()).orElse(null)));
            setFlags(r, currentUserId);
            return r;
        }).toList();

        PagedResponse<CommentResponse> res = new PagedResponse<>();
        res.setContent(content);
        res.setTotalElements(page.getTotalElements());
        res.setTotalPages(page.getTotalPages());
        res.setPage(page.getNumber());
        res.setSize(page.getSize());
        res.setLast(page.isLast());
        return res;
    }

    @Override
    public PagedResponse<CommentResponse> getCommentTree(UUID filmId, Pageable pageable, String sortBy, String direction) {
        Sort.Direction dir = "asc".equalsIgnoreCase(direction) ? Sort.Direction.ASC : Sort.Direction.DESC;
        Sort sort = Sort.by(dir, (sortBy == null || sortBy.isBlank()) ? "createdAt" : sortBy);
        Pageable p = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort);

        UUID currentUserId = getCurrentUserId();

        Page<Comment> rootPage = commentRepository.findByFilmIdAndParentIdIsNull(filmId, p);
        List<Comment> roots = rootPage.getContent();

        List<Comment> all = commentRepository.findByFilmId(filmId);
        Map<UUID, CommentResponse> map = all.stream().map(c -> {
            CommentResponse r = commentMapper.toResponse(c);
            r.setUser(userMapper.toResponse(userRepository.findById(c.getUserId()).orElse(null)));
            setFlags(r, currentUserId);
            return r;
        }).collect(Collectors.toMap(CommentResponse::getId, c -> c));

        for (CommentResponse c : map.values()) {
            if (c.getParentId() != null) {
                CommentResponse parent = map.get(c.getParentId());
                if (parent != null) parent.getReplies().add(c);
            }
        }

        List<CommentResponse> rootResponses = roots.stream()
                .map(c -> map.get(c.getId()))
                .filter(Objects::nonNull)
                .toList();

        PagedResponse<CommentResponse> res = new PagedResponse<>();
        res.setContent(rootResponses);
        res.setTotalElements(rootPage.getTotalElements());
        res.setTotalPages(rootPage.getTotalPages());
        res.setPage(rootPage.getNumber());
        res.setSize(rootPage.getSize());
        res.setLast(rootPage.isLast());
        return res;
    }

    @Override
    public void toggleLike(UUID commentId, UUID userId) {
        Comment c = commentRepository.findById(commentId)
                .orElseThrow(() -> new EntityNotFoundException("Comment không tồn tại"));

        Optional<CommentLike> existing = commentLikeRepository.findByCommentIdAndUserId(commentId, userId);
        if (existing.isPresent()) {
            commentLikeRepository.delete(existing.get());
            c.setLikeCount(Math.max(0, c.getLikeCount() - 1));
        } else {
            commentLikeRepository.save(new CommentLike(null, commentId, userId, Instant.now()));
            c.setLikeCount(c.getLikeCount() + 1);
        }
        commentRepository.save(c);
    }

    // === helper ===
    private UUID getCurrentUserId() {
        try {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.getPrincipal() instanceof UUID uid) {
                return uid;
            }
        } catch (Exception ignored) {}
        return null;
    }

    private void setFlags(CommentResponse r, UUID currentUserId) {
        if (currentUserId == null) {
            r.setLiked(false);
            r.setCanModify(false);
            return;
        }

        boolean liked = commentLikeRepository.existsByCommentIdAndUserId(r.getId(), currentUserId);
        r.setLiked(liked);

        boolean canModify = false;
        Optional<User> opt = userRepository.findById(currentUserId);
        if (opt.isPresent()) {
            User u = opt.get();
            if (u.getRole().name().equalsIgnoreCase("ADMIN") || Objects.equals(r.getUser().getId(), currentUserId)) {
                canModify = true;
            }
        }
        r.setCanModify(canModify);
    }
}
