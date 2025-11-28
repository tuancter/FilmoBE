package com.groupx.film_server.service;

import com.groupx.film_server.dto.request.UpdatePasswordRequest;
import com.groupx.film_server.dto.request.UserUpdateRequest;
import com.groupx.film_server.dto.response.PagedResponse;
import com.groupx.film_server.dto.response.UserResponse;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

/**
 * UserService - xử lý nghiệp vụ người dùng
 * Section: INTERFACE
 */
public interface UserService {
    UserResponse getProfile(UUID currentUserId);
    UserResponse updateProfile(UUID currentUserId, UserUpdateRequest update);
    void updatePassword(UUID currentUserId, UpdatePasswordRequest req);
    PagedResponse<UserResponse> searchUsers(String keyword, Pageable pageable);
    UserResponse getUserById(UUID id);
    void deleteUser(UUID id);
    UserResponse updateRole(UUID id, String role);
    UserResponse updateStatus(UUID id, String status);

    // ===== ADMIN: UPDATE & DELETE BULK =====
    UserResponse updateUserByAdmin(UUID id, UserUpdateRequest update);
    void deleteUsersBulk(List<UUID> ids);
}
