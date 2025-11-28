package com.groupx.film_server.dto.request;

import lombok.*;

/**
 * DTO yêu cầu hoàn tiền
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RefundRequest {
    private Long subscriptionId;
}
