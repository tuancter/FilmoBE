package com.groupx.film_server.service.impl;

import com.groupx.film_server.dto.request.UpdatePasswordRequest;
import com.groupx.film_server.dto.request.UserUpdateRequest;
import com.groupx.film_server.dto.response.PagedResponse;
import com.groupx.film_server.dto.response.UserResponse;
import com.groupx.film_server.entity.User;
import com.groupx.film_server.enums.Role;
import com.groupx.film_server.enums.Sex;
import com.groupx.film_server.enums.Status;
import com.groupx.film_server.exception.AppException;
import com.groupx.film_server.mapper.UserMapper;
import com.groupx.film_server.repository.*;
import com.groupx.film_server.service.UserService;
import com.groupx.film_server.util.file.FileUtil;
import com.groupx.film_server.util.file.PathUtils;
import jakarta.persistence.EntityNotFoundException;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * UserServiceImpl - xử lý nghiệp vụ người dùng
 *
 * Sections:
 *  - CRUD
 *  - AUTH & PASSWORD
 *  - SEARCH & ADMIN
 */
@Service
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final UserMapper userMapper;
    private final BCryptPasswordEncoder passwordEncoder;
    private final PathUtils pathUtils;

    private final CommentRepository commentRepository;
    private final CommentLikeRepository commentLikeRepository;
    private final FavoriteRepository favoriteRepository;
    private final FilmProgressRepository filmProgressRepository;
    private final FilmViewRepository filmViewRepository;
    private final FilmRepository filmRepository;
    private final TransactionRepository transactionRepository;

    public UserServiceImpl(UserRepository userRepository,
                           UserMapper userMapper,
                           BCryptPasswordEncoder passwordEncoder,
                           PathUtils pathUtils,
                           CommentRepository commentRepository,
                           CommentLikeRepository commentLikeRepository,
                           FavoriteRepository favoriteRepository,
                           FilmProgressRepository filmProgressRepository,
                           FilmViewRepository filmViewRepository,
                           FilmRepository filmRepository,
                           TransactionRepository transactionRepository) {
        this.userRepository = userRepository;
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
        this.pathUtils = pathUtils;
        this.commentRepository = commentRepository;
        this.commentLikeRepository = commentLikeRepository;
        this.favoriteRepository = favoriteRepository;
        this.filmProgressRepository = filmProgressRepository;
        this.filmViewRepository = filmViewRepository;
        this.filmRepository = filmRepository;
        this.transactionRepository = transactionRepository;
    }

    // ===== CRUD =====
    @Override
    public UserResponse getProfile(UUID currentUserId) {
        User u = userRepository.findById(currentUserId)
                .orElseThrow(() -> new EntityNotFoundException("Người dùng không tồn tại"));
        return userMapper.toResponse(u);
    }

    @Override
    public UserResponse updateProfile(UUID currentUserId, UserUpdateRequest update) {
        User u = userRepository.findById(currentUserId)
                .orElseThrow(() -> new EntityNotFoundException("Người dùng không tồn tại"));

        if (update.getDisplayName() != null) u.setDisplayName(update.getDisplayName());
        if (update.getAvatarURL() != null) u.setAvatarURL(update.getAvatarURL());
        if (update.getBio() != null) u.setBio(update.getBio());
        if (update.getAddress() != null) u.setAddress(update.getAddress());
        if (update.getSex() != null) {
            try { u.setSex(Sex.valueOf(update.getSex().toUpperCase())); } catch (Exception ignored) {}
        }

        u.setUpdatedAt(Instant.now());
        userRepository.save(u);
        return userMapper.toResponse(u);
    }

    @Override
    @Transactional
    public void deleteUser(UUID id) {
        User u = userRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Người dùng không tồn tại"));

        // 1. Dissociate transactions
        transactionRepository.setUserNullByUserId(id);

        // 2. Xóa dữ liệu liên quan (comment, likes, favorites, views, progress)
        commentLikeRepository.deleteAllByUserId(id);
        commentRepository.deleteAllByUserId(id);

        // Giảm likeCount cho film nếu có favorite
        favoriteRepository.findByUserId(id).forEach(fav ->
                filmRepository.findById(fav.getFilmId()).ifPresent(film -> {
                    film.setLikeCount(Math.max(0, film.getLikeCount() - 1));
                    filmRepository.save(film);
                })
        );
        favoriteRepository.deleteAllByUserId(id);

        // Giảm viewCount nếu có filmView
        filmViewRepository.findByUserId(id).forEach(view ->
                filmRepository.findById(view.getFilmId()).ifPresent(film -> {
                    film.setViewCount(Math.max(0, film.getViewCount() - 1));
                    filmRepository.save(film);
                })
        );
        filmViewRepository.deleteAllByUserId(id);
        filmProgressRepository.deleteAllByUserId(id);

        // 3. Xóa avatar nếu có
        if (u.getAvatarURL() != null && !u.getAvatarURL().isBlank()) {
            try {
                String filename = u.getAvatarURL().substring(u.getAvatarURL().lastIndexOf('/') + 1);
                Path avatarPath = pathUtils.avatarUserPath().resolve(filename);
                FileUtil.deleteFile(avatarPath.toString());
            } catch (Exception e) {
                throw new AppException(HttpStatus.INTERNAL_SERVER_ERROR, "Không thể xóa avatar người dùng", e);
            }
        }

        // 4. Xóa user (JPA tự xóa subscription + notification)
        userRepository.delete(u);
    }


    // ===== AUTH & PASSWORD =====
    @Override
    public void updatePassword(UUID currentUserId, UpdatePasswordRequest req) {
        User u = userRepository.findById(currentUserId)
                .orElseThrow(() -> new EntityNotFoundException("Người dùng không tồn tại"));
        if (!passwordEncoder.matches(req.getOldPassword(), u.getPassword())) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Mật khẩu cũ không chính xác");
        }
        u.setPassword(passwordEncoder.encode(req.getNewPassword()));
        u.setUpdatedAt(Instant.now());
        userRepository.save(u);
    }

    // ===== SEARCH & ADMIN =====
    @Override
    public PagedResponse<UserResponse> searchUsers(String keyword, Pageable pageable) {
        Page<User> page = (keyword == null || keyword.isBlank())
                ? userRepository.findAll(pageable)
                : userRepository.findByUsernameContainingIgnoreCaseOrDisplayNameContainingIgnoreCaseOrEmailContainingIgnoreCase(keyword, keyword, keyword, pageable);

        PagedResponse<UserResponse> res = new PagedResponse<>();
        res.setContent(page.getContent().stream().map(userMapper::toResponse).collect(Collectors.toList()));
        res.setTotalElements(page.getTotalElements());
        res.setTotalPages(page.getTotalPages());
        res.setPage(page.getNumber());
        res.setSize(page.getSize());
        res.setLast(page.isLast());
        return res;
    }

    @Override
    public UserResponse getUserById(UUID id) {
        User u = userRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Người dùng không tồn tại"));
        return userMapper.toResponse(u);
    }

    @Override
    public UserResponse updateRole(UUID id, String role) {
        User u = userRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Người dùng không tồn tại"));
        try { u.setRole(Role.valueOf(role)); }
        catch (Exception ex) { throw new AppException(HttpStatus.BAD_REQUEST, "Role không hợp lệ"); }
        userRepository.save(u);
        return userMapper.toResponse(u);
    }

    @Override
    public UserResponse updateStatus(UUID id, String status) {
        User u = userRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Người dùng không tồn tại"));
        try { u.setStatus(Status.valueOf(status)); }
        catch (Exception ex) { throw new AppException(HttpStatus.BAD_REQUEST, "Status không hợp lệ"); }
        userRepository.save(u);
        return userMapper.toResponse(u);
    }

    // ===== ADMIN: UPDATE & DELETE BULK =====
    @Override
    public UserResponse updateUserByAdmin(UUID id, UserUpdateRequest update) {
        User u = userRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Người dùng không tồn tại"));

        if (update.getDisplayName() != null) u.setDisplayName(update.getDisplayName());
        if (update.getAvatarURL() != null) u.setAvatarURL(update.getAvatarURL());
        if (update.getBio() != null) u.setBio(update.getBio());
        if (update.getAddress() != null) u.setAddress(update.getAddress());
        if (update.getSex() != null) {
            try { u.setSex(Sex.valueOf(update.getSex().toUpperCase())); } catch (Exception ignored) {}
        }

        u.setUpdatedAt(Instant.now());
        userRepository.save(u);
        return userMapper.toResponse(u);
    }

    @Override
    @Transactional
    public void deleteUsersBulk(List<UUID> ids) {
        if (ids == null || ids.isEmpty()) return;
        for (UUID id : ids) {
            try {
                deleteUser(id);
            } catch (Exception e) {
                // Có thể log lỗi nếu cần, nhưng không dừng toàn bộ quá trình
            }
        }
    }

}
