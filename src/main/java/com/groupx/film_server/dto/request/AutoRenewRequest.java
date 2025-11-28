package com.groupx.film_server.dto.request;

import lombok.*;

/**
 * DTO bật/tắt auto renew
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AutoRenewRequest {
    private Long subscriptionId;
    private Boolean autoRenew;
}
