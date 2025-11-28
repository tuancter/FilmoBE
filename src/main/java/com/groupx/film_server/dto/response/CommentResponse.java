package com.groupx.film_server.dto.response;

import lombok.Data;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Data
public class CommentResponse {
    private UUID id;
    private UUID filmId;
    private UserResponse user;
    private String content;
    private UUID parentId;
    private long likeCount;
    private Instant createdAt;
    private Instant updatedAt;
    private boolean isLiked;     // true nếu user hiện tại đã like comment này
    private boolean canModify;   // true nếu user hiện tại là admin hoặc là người tạo comment
    private List<CommentResponse> replies = new ArrayList<>();
}
