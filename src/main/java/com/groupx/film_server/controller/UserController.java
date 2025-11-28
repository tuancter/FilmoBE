package com.groupx.film_server.controller;

import com.groupx.film_server.dto.request.UpdatePasswordRequest;
import com.groupx.film_server.dto.request.UserUpdateRequest;
import com.groupx.film_server.dto.response.*;
import com.groupx.film_server.service.FilmService;
import com.groupx.film_server.service.UserService;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * UserController - quản lý người dùng
 * Section: CONTROLLER
 */
@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService, FilmService filmService) {
        this.userService = userService;
    }

    // ===== ADMIN: SEARCH USERS =====
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<PagedResponse<UserResponse>>> searchUsers(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction) {

        Sort.Direction dir = "asc".equalsIgnoreCase(direction) ? Sort.Direction.ASC : Sort.Direction.DESC;
        Pageable pageable = PageRequest.of(page, size, Sort.by(dir, sortBy));
        return ResponseEntity.ok(ApiResponse.ok(
                "Lấy danh sách người dùng thành công",
                userService.searchUsers(keyword, pageable)
        ));
    }

    // ===== ADMIN: GET USER BY ID =====
    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN') or #id == principal")
    public ResponseEntity<ApiResponse<UserResponse>> getUser(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok("Lấy thông tin người dùng thành công", userService.getUserById(id)));
    }

    // ===== ADMIN: DELETE USER =====
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> deleteUser(@PathVariable UUID id) {
        userService.deleteUser(id);
        return ResponseEntity.ok(ApiResponse.ok("Xóa người dùng thành công"));
    }

    // ===== USER: PROFILE =====
    @GetMapping("/profile")
    public ResponseEntity<ApiResponse<UserResponse>> getProfile(@AuthenticationPrincipal UUID currentUserId) {
        return ResponseEntity.ok(ApiResponse.ok("Lấy thông tin cá nhân thành công", userService.getProfile(currentUserId)));
    }

    @PutMapping("/profile")
    public ResponseEntity<ApiResponse<UserResponse>> updateProfile(
            @AuthenticationPrincipal UUID currentUserId,
            @RequestBody UserUpdateRequest update) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Cập nhật thông tin cá nhân thành công",
                userService.updateProfile(currentUserId, update)
        ));
    }

    @PutMapping("/profile/password")
    public ResponseEntity<ApiResponse<Void>> updatePassword(
            @AuthenticationPrincipal UUID currentUserId,
            @Valid @RequestBody UpdatePasswordRequest req) {
        userService.updatePassword(currentUserId, req);
        return ResponseEntity.ok(ApiResponse.ok("Cập nhật mật khẩu thành công"));
    }

    // ===== ADMIN: UPDATE ROLE / STATUS =====
    @PutMapping("/{id}/role")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<UserResponse>> updateRole(@PathVariable UUID id, @RequestParam String role) {
        return ResponseEntity.ok(ApiResponse.ok("Cập nhật vai trò thành công", userService.updateRole(id, role)));
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<UserResponse>> updateStatus(@PathVariable UUID id, @RequestParam String status) {
        return ResponseEntity.ok(ApiResponse.ok("Cập nhật trạng thái thành công", userService.updateStatus(id, status)));
    }

    // ===== ADMIN: UPDATE USER =====
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<UserResponse>> updateUserByAdmin(
            @PathVariable UUID id,
            @RequestBody UserUpdateRequest update) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Cập nhật thông tin người dùng thành công",
                userService.updateUserByAdmin(id, update)
        ));
    }

    // ===== ADMIN: DELETE USERS BULK =====
    @DeleteMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> deleteUsersBulk(@RequestBody List<UUID> ids) {
        userService.deleteUsersBulk(ids);
        return ResponseEntity.ok(ApiResponse.ok("Xóa người dùng hàng loạt thành công"));
    }

}
