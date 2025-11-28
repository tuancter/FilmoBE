package com.groupx.film_server.util.specifications;

import com.groupx.film_server.entity.Transaction;
import com.groupx.film_server.entity.User;
import com.groupx.film_server.enums.TransactionStatus;
import com.groupx.film_server.enums.TransactionType;
import org.springframework.data.jpa.domain.Specification;

import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Specification builder cho Transaction:
 * - filter theo user
 * - keyword (vnPayOrderInfo, vnPayTxnRef)
 * - types (TOPUP, SUBSCRIPTION_PURCHASE, REFUND)
 * - statuses (PENDING, SUCCESS, FAILED)
 * - date range (createdAt)
 */
public class TransactionSpecification {

    public static Specification<Transaction> filter(
            User user,                      // nếu null => không filter theo user (admin)
            String keyword,
            List<String> types,
            List<String> statuses,
            Instant from,
            Instant to
    ) {
        return (root, query, cb) -> {
            var predicates = cb.conjunction();

            if (user != null) {
                predicates = cb.and(predicates, cb.equal(root.get("user"), user));
            }

            if (keyword != null && !keyword.isBlank()) {
                String kw = "%" + keyword.trim().toLowerCase() + "%";
                predicates = cb.and(predicates, cb.or(
                        cb.like(cb.lower(root.get("vnPayOrderInfo")), kw),
                        cb.like(cb.lower(root.get("vnPayTxnRef")), kw)
                ));
            }

            if (types != null && !types.isEmpty()) {
                List<TransactionType> tlist = types.stream()
                        .map(String::trim)
                        .filter(s -> !s.isEmpty())
                        .map(String::toUpperCase)
                        .map(TransactionType::valueOf)
                        .collect(Collectors.toList());
                predicates = cb.and(predicates, root.get("type").in(tlist));
            }

            if (statuses != null && !statuses.isEmpty()) {
                List<TransactionStatus> slist = statuses.stream()
                        .map(String::trim)
                        .filter(s -> !s.isEmpty())
                        .map(String::toUpperCase)
                        .map(TransactionStatus::valueOf)
                        .collect(Collectors.toList());
                predicates = cb.and(predicates, root.get("status").in(slist));
            }

            if (from != null) {
                predicates = cb.and(predicates, cb.greaterThanOrEqualTo(root.get("createdAt"), from));
            }
            if (to != null) {
                predicates = cb.and(predicates, cb.lessThanOrEqualTo(root.get("createdAt"), to));
            }

            return predicates;
        };
    }
}
