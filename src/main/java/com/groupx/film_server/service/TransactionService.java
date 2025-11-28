package com.groupx.film_server.service;

import com.groupx.film_server.dto.response.TransactionResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Service interface cho Transaction module.
 *
 * NOTE: Đây là interface (khung). Logic thực tế viết trong TransactionServiceImpl (Phase 5).
 */
public interface TransactionService {

    /**
     * Lấy danh sách transaction theo filter, paging, sort.
     *
     * Nếu userId != null: trả về giao dịch của user đó (admin có thể truyền userId để tra soát).
     * Nếu userId == null: ServiceImpl sẽ lấy userId từ context (current user) hoặc trả toàn bộ cho admin.
     *
     * @param userId    optional, UUID của user (admin có thể truyền để tra soát)
     * @param keyword   optional, tìm theo vnPayOrderInfo hoặc vnPayTxnRef
     * @param types     optional, danh sách TransactionType (chuỗi mã phía controller sẽ chuyển)
     * @param statuses  optional, danh sách TransactionStatus
     * @param from      optional, epoch millis bắt đầu (inclusive)
     * @param to        optional, epoch millis kết thúc (inclusive)
     * @param pageable  paging + sort
     * @return page transaction response
     */
    Page<TransactionResponse> getTransactions(
            UUID userId,
            String keyword,
            List<String> types,
            List<String> statuses,
            Instant from,
            Instant to,
            Pageable pageable
    );

    /**
     * Lấy chi tiết transaction theo id (admin hoặc owner).
     */
    TransactionResponse getById(Long id, UUID currentUserId);
}
