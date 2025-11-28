package com.groupx.film_server.dto.response;

import lombok.*;

/**
 * Kết quả trả về khi tạo yêu cầu thanh toán VNPay thành công
 * - redirectUrl: URL người dùng sẽ được chuyển tới để thanh toán
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentRedirectResponse {
    private String redirectUrl;
    private String message;
}
