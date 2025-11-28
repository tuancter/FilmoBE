package com.groupx.film_server.controller;

import com.groupx.film_server.dto.request.TopicRequest;
import com.groupx.film_server.dto.response.PagedResponse;
import com.groupx.film_server.dto.response.TopicResponse;
import com.groupx.film_server.dto.response.ApiResponse;
import com.groupx.film_server.service.TopicService;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/topics")
public class TopicController {

    private final TopicService topicService;

    public TopicController(TopicService topicService) {
        this.topicService = topicService;
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<TopicResponse>> create(@Valid @RequestBody TopicRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Thêm chủ đề thành công", topicService.create(req)));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<TopicResponse>> update(@PathVariable UUID id, @RequestBody TopicRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Cập nhật chủ đề thành công", topicService.update(id, req)));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable UUID id) {
        topicService.delete(id);
        return ResponseEntity.ok(ApiResponse.ok("Xóa chủ đề thành công"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<TopicResponse>> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok("Lấy thông tin chủ đề thành công", topicService.getById(id)));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PagedResponse<TopicResponse>>> getAll(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(ApiResponse.ok(
                "Lấy danh sách chủ đề thành công",
                topicService.getAll(keyword, sortBy, direction, pageable)
        ));
    }
}
