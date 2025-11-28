package com.groupx.film_server.util.specifications;

import com.groupx.film_server.entity.SubscriptionPlan;
import org.springframework.data.jpa.domain.Specification;

public class SubscriptionSpecification {

    /**
     * Filter plans by keyword (search in name & description) and by active flag if provided.
     * keyword: text
     */
    public static Specification<SubscriptionPlan> filterByKeyword(String keyword) {
        return (root, query, cb) -> {
            var predicates = cb.conjunction();
            if (keyword != null && !keyword.isBlank()) {
                var kw = "%" + keyword.trim().toLowerCase() + "%";
                predicates = cb.and(predicates,
                        cb.or(
                                cb.like(cb.lower(root.get("name")), kw),
                                cb.like(cb.lower(root.get("description")), kw),
                                cb.like(cb.lower(root.get("code")), kw)
                        ));
            }
            return predicates;
        };
    }
}
