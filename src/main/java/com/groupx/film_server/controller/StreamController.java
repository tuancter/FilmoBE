package com.groupx.film_server.controller;

import com.groupx.film_server.service.StreamService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.util.UUID;

/**
 * Controller phục vụ stream HLS cho video player.
 * Trả về nội dung file master.m3u8 đã được lọc theo gói subscription.
 *
 * Lưu ý: frontend truyền userId qua request param (vì video.js không gửi header JWT được).
 */
@RestController
@RequestMapping("/api/stream")
@RequiredArgsConstructor
public class StreamController {

    private final StreamService streamService;

    /**
     * Trả về nội dung file master.m3u8 theo gói subscription.
     * Ví dụ: GET /api/stream/{slug}?userId=...
     */
    @GetMapping(value = "/{slug}", produces = MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<String> getMasterM3u8(
            @PathVariable String slug,
            @RequestParam UUID userId
    ) throws IOException {
        String content = streamService.getFilteredMasterM3u8(slug, userId);
        return ResponseEntity.ok(content);
    }
}
