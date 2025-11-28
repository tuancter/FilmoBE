package com.groupx.film_server.service.impl;

import com.groupx.film_server.dto.response.TransactionResponse;
import com.groupx.film_server.entity.Transaction;
import com.groupx.film_server.entity.User;
import com.groupx.film_server.enums.Role;
import com.groupx.film_server.exception.AppException;
import com.groupx.film_server.mapper.TransactionMapper;
import com.groupx.film_server.repository.TransactionRepository;
import com.groupx.film_server.repository.UserRepository;
import com.groupx.film_server.service.TransactionService;
import com.groupx.film_server.util.specifications.TransactionSpecification;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Triển khai logic chính cho Transaction module.
 *
 * Chức năng:
 *  - Lấy danh sách transaction (filter, sort, paging)
 *  - Lấy chi tiết transaction theo id (admin / owner)
 *
 * Quy tắc phân quyền:
 *  - User bình thường: chỉ thấy giao dịch của chính mình
 *  - Admin: có thể truyền userId để tra soát giao dịch của user khác
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TransactionServiceImpl implements TransactionService {

    private final TransactionRepository transactionRepository;
    private final UserRepository userRepository;
    private final TransactionMapper transactionMapper;

    // ===================== LẤY DANH SÁCH GIAO DỊCH ===================== //

    /**
     * Lấy danh sách transaction theo filter, phân trang, sắp xếp.
     */
    @Override
    public Page<TransactionResponse> getTransactions(
            UUID userId,
            String keyword,
            List<String> types,
            List<String> statuses,
            Instant from,
            Instant to,
            Pageable pageable
    ) {
        // Lấy user hiện tại từ SecurityContext (để kiểm tra quyền)
        UUID currentUserId = extractCurrentUserId();
        User currentUser = userRepository.findById(currentUserId)
                .orElseThrow(() -> new AppException(HttpStatus.UNAUTHORIZED, "Không xác định được người dùng hiện tại"));

        // Xác định phạm vi dữ liệu được phép xem
        User filterUser = null;
        if (userId != null) {
            if (!currentUser.getRole().equals(Role.ADMIN) && !userId.equals(currentUserId)) {
                throw new AppException(HttpStatus.FORBIDDEN, "Bạn không có quyền tra soát giao dịch của người khác");
            }
            filterUser = userRepository.findById(userId)
                    .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy người dùng được chỉ định"));
        } else if (!currentUser.getRole().equals(Role.ADMIN)) {
            filterUser = currentUser; // user bình thường chỉ được xem giao dịch của chính mình
        }

        // Tạo specification filter
        var spec = TransactionSpecification.filter(filterUser, keyword, types, statuses, from, to);
        Page<Transaction> page = transactionRepository.findAll(spec, pageable);
        return page.map(transactionMapper::toResponse);
    }

    // ===================== LẤY CHI TIẾT GIAO DỊCH ===================== //

    /**
     * Lấy chi tiết transaction theo id.
     * Admin có thể xem tất cả, user chỉ xem được giao dịch của mình.
     */
    @Override
    public TransactionResponse getById(Long id, UUID currentUserId) {
        Transaction txn = transactionRepository.findById(id)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy giao dịch"));

        User currentUser = userRepository.findById(currentUserId)
                .orElseThrow(() -> new AppException(HttpStatus.UNAUTHORIZED, "Không xác định được người dùng"));

        if (!currentUser.getRole().equals(Role.ADMIN)
                && !txn.getUser().getId().equals(currentUser.getId())) {
            throw new AppException(HttpStatus.FORBIDDEN, "Không được phép xem giao dịch của người khác");
        }

        return transactionMapper.toResponse(txn);
    }

    // ===================== HELPER ===================== //

    /**
     * Helper lấy userId hiện tại từ context.
     */
    private UUID extractCurrentUserId() {
        Object principal = SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        if (principal instanceof UUID uuid) {
            return uuid;
        }
        throw new AppException(HttpStatus.UNAUTHORIZED, "Không xác định được người dùng hiện tại");
    }
}
