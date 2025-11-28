package com.groupx.film_server.dto.response;

import lombok.*;

/**
 * DTO tóm tắt kết quả AutoRenew / Reminder job
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AutoRenewResultResponse {
    private int totalChecked;
    private int renewed;
    private int failed;
    private int remindersSent;
}
