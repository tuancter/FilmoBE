package com.groupx.film_server.util.specifications;

import com.groupx.film_server.entity.Notification;
import com.groupx.film_server.entity.User;
import org.springframework.data.jpa.domain.Specification;

public class NotificationSpecification {
    public static Specification<Notification> filterByUserAndKeyword(User user, String keyword) {
        return (root, query, cb) -> {
            var predicates = cb.conjunction();
            predicates = cb.and(predicates, cb.equal(root.get("user"), user));
            if (keyword != null && !keyword.isBlank()) {
                var kw = "%" + keyword.trim().toLowerCase() + "%";
                predicates = cb.and(predicates,
                        cb.or(
                                cb.like(cb.lower(root.get("title")), kw),
                                cb.like(cb.lower(root.get("content")), kw)
                        ));
            }
            return predicates;
        };
    }
}
