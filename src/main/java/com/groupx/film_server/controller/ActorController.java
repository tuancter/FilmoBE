package com.groupx.film_server.controller;

import com.groupx.film_server.dto.request.ActorRequest;
import com.groupx.film_server.dto.response.ActorResponse;
import com.groupx.film_server.dto.response.PagedResponse;
import com.groupx.film_server.dto.response.ApiResponse;
import com.groupx.film_server.service.ActorService;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/actors")
public class ActorController {

    private final ActorService actorService;

    public ActorController(ActorService actorService) {
        this.actorService = actorService;
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<ActorResponse>> create(@Valid @RequestBody ActorRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Thêm diễn viên thành công", actorService.create(req)));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<ActorResponse>> update(@PathVariable UUID id, @RequestBody ActorRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Cập nhật diễn viên thành công", actorService.update(id, req)));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable UUID id) {
        actorService.delete(id);
        return ResponseEntity.ok(ApiResponse.ok("Xóa diễn viên thành công"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ActorResponse>> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok("Lấy thông tin diễn viên thành công", actorService.getById(id)));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PagedResponse<ActorResponse>>> getAll(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction) {

        Sort.Direction dir = "asc".equalsIgnoreCase(direction) ? Sort.Direction.ASC : Sort.Direction.DESC;
        Pageable pageable = PageRequest.of(page, size, Sort.by(dir, sortBy));

        return ResponseEntity.ok(ApiResponse.ok(
                "Lấy danh sách diễn viên thành công",
                actorService.getAll(keyword, pageable)
        ));
    }
}
