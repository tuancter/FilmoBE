package com.groupx.film_server.controller;

import com.groupx.film_server.dto.response.ApiResponse;
import com.groupx.film_server.dto.response.TransactionResponse;
import com.groupx.film_server.service.TransactionService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Controller tra soát giao dịch (user + admin).
 *
 * Quy tắc:
 * - User bình thường chỉ xem giao dịch của mình (không truyền userId)
 * - Admin có thể truyền userId để tra soát cho user khác
 *
 * Các filter nhỏ được truyền bằng RequestParam để giảm số lượng DTO.
 */
@RestController
@RequestMapping("/api/transactions")
@RequiredArgsConstructor
public class TransactionController {

    private final TransactionService transactionService;

    /**
     * Lấy danh sách giao dịch theo filter.
     *
     * @param userId    (admin only) UUID của user để tra soát; user thông thường bỏ trống
     * @param keyword   tìm kiếm theo vnPayOrderInfo hoặc vnPayTxnRef
     * @param types     list of transaction type (VD: types=TOPUP&types=REFUND)
     * @param statuses  list of statuses (VD: statuses=SUCCESS&statuses=FAILED)
     * @param from      epoch millis bắt đầu (inclusive)
     * @param to        epoch millis kết thúc (inclusive)
     * @param pageable  paging + sort
     */
    @GetMapping
    public ResponseEntity<ApiResponse<Page<TransactionResponse>>> getTransactions(
            @RequestParam(required = false) UUID userId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) List<String> types,
            @RequestParam(required = false) List<String> statuses,
            @RequestParam(required = false) Long from,
            @RequestParam(required = false) Long to,
            Pageable pageable,
            @AuthenticationPrincipal UUID currentUserId
    ) {
        // Quyền: nếu user truyền userId khác currentUserId và không phải admin -> ServiceImpl sẽ kiểm tra / cấm.
        Instant fromInstant = (from == null) ? null : Instant.ofEpochMilli(from);
        Instant toInstant = (to == null) ? null : Instant.ofEpochMilli(to);

        Page<TransactionResponse> page = transactionService.getTransactions(
                userId, keyword, types, statuses, fromInstant, toInstant, pageable
        );
        return ResponseEntity.ok(ApiResponse.ok(page));
    }

    /**
     * Lấy chi tiết transaction theo id.
     * Admin hoặc owner mới được phép xem (kiểm tra trong ServiceImpl).
     */
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<TransactionResponse>> getById(
            @PathVariable Long id,
            @AuthenticationPrincipal UUID currentUserId
    ) {
        TransactionResponse res = transactionService.getById(id, currentUserId);
        return ResponseEntity.ok(ApiResponse.ok(res));
    }
}
