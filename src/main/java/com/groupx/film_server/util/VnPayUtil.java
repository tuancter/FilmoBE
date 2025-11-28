package com.groupx.film_server.util;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.UnsupportedEncodingException;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.time.Instant;
import java.util.*;

@Component
@Slf4j
public class VnPayUtil {

    @Value("${vnpay.url}")
    private String vnpayUrl;

    @Value("${vnpay.tmnCode}")
    private String tmnCode;

    @Value("${vnpay.hashSecret}")
    private String hashSecret;

    @Value("${vnpay.returnUrl}")
    private String returnUrl;

//    @Value("${vnpay.ipnUrl}")
//    private String ipnUrl;

    /**
     * Sinh URL thanh toán VNPay (sandbox)
     * @param amount số tiền (VNĐ)
     * @param txnRef mã giao dịch nội bộ (unique)
     * @param orderInfo mô tả đơn hàng
     */
    public String buildPaymentUrl(BigDecimal amount, String txnRef, String orderInfo) {
        Map<String, String> vnpParams = new HashMap<>();
        vnpParams.put("vnp_Version", "2.1.0");
        vnpParams.put("vnp_Command", "pay");
        vnpParams.put("vnp_TmnCode", tmnCode);
        vnpParams.put("vnp_Amount", amount.multiply(BigDecimal.valueOf(100)).toBigInteger().toString());
        vnpParams.put("vnp_CurrCode", "VND");
        vnpParams.put("vnp_TxnRef", txnRef);
        vnpParams.put("vnp_OrderInfo", orderInfo);
        vnpParams.put("vnp_OrderType", "other");
        vnpParams.put("vnp_Locale", "vn");
        vnpParams.put("vnp_ReturnUrl", returnUrl);
//        vnpParams.put("vnp_IpnUrl", ipnUrl);
        vnpParams.put("vnp_IpAddr", "127.0.0.1"); // hardcode vì có deploy đâu

        SimpleDateFormat sdf = new SimpleDateFormat("yyyyMMddHHmmss");
        String createDate = sdf.format(new Date());
        vnpParams.put("vnp_CreateDate", createDate);

        String expireDate = sdf.format(Date.from(Instant.now().plusSeconds(15 * 60)));
        vnpParams.put("vnp_ExpireDate", expireDate);

        // Optional: thêm để đồng bộ checksum type
        vnpParams.put("vnp_SecureHashType", "HmacSHA512");

        // Sắp xếp thứ tự key (bắt buộc theo tài liệu)
        Map<String, String> sortedParams = new TreeMap<>(vnpParams);

        // Loại bỏ trường vnp_SecureHashType trước khi build hash
        sortedParams.remove("vnp_SecureHashType");

        // Build chuỗi hashData (phải encode value)
        String hashData = buildHashData(sortedParams);
        String secureHash = hmacSHA512(hashSecret, hashData);

        // Build queryString để redirect
        String query = buildQueryString(new TreeMap<>(vnpParams)); // vẫn giữ vnp_SecureHashType trong URL hiển thị

//        log.info("VNPAY => paramsRaw: {}", vnpParams);
//        log.info("VNPAY => sortedParams (for hash): {}", sortedParams);
//        log.info("VNPAY => hashData: {}", hashData);
//        log.info("VNPAY => computedSecureHash: {}", secureHash);
//        log.info("VNPAY => hashSecretUsed(masked): {}****{}", hashSecret.substring(0, 3), hashSecret.substring(hashSecret.length()-3));

//        String finalUrl = vnpayUrl + "?" + query + "&vnp_SecureHash=" + secureHash;
//        log.info("VNPAY => finalPaymentUrl: {}", finalUrl);
//        return finalUrl;


        return vnpayUrl + "?" + query + "&vnp_SecureHash=" + secureHash;
    }

    /**
     * Kiểm tra checksum VNPay callback
     */
    public boolean validateSignature(Map<String, String> params) {
        if (params == null || params.isEmpty()) return false;
        String vnpSecureHash = params.get("vnp_SecureHash");
        if (vnpSecureHash == null) return false;

        Map<String, String> sorted = new TreeMap<>(params);
        sorted.remove("vnp_SecureHash");
        sorted.remove("vnp_SecureHashType");

        String hashData = buildHashData(sorted);
        String myHash = hmacSHA512(hashSecret, hashData);
        return myHash.equalsIgnoreCase(vnpSecureHash);
    }

    // Build query string (encode)
    private static String buildQueryString(Map<String, String> params) {
        StringBuilder query = new StringBuilder();
        try {
            for (Iterator<Map.Entry<String, String>> it = params.entrySet().iterator(); it.hasNext();) {
                Map.Entry<String, String> entry = it.next();
                query.append(URLEncoder.encode(entry.getKey(), StandardCharsets.US_ASCII.toString()))
                        .append('=')
                        .append(URLEncoder.encode(entry.getValue(), StandardCharsets.US_ASCII.toString()));
                if (it.hasNext()) query.append('&');
            }
        } catch (UnsupportedEncodingException e) {
            log.error("Encoding query params error", e);
        }
        return query.toString();
    }

    // Build hash data (phải encode key và value theo chuẩn URL encoding UTF-8)
    private static String buildHashData(Map<String, String> params) {
        StringBuilder sb = new StringBuilder();
        try {
            for (Iterator<Map.Entry<String, String>> it = params.entrySet().iterator(); it.hasNext();) {
                Map.Entry<String, String> entry = it.next();
                sb.append(URLEncoder.encode(entry.getKey(), StandardCharsets.US_ASCII.toString()))
                        .append('=')
                        .append(URLEncoder.encode(entry.getValue(), StandardCharsets.US_ASCII.toString()));
                if (it.hasNext()) sb.append('&');
            }
        } catch (UnsupportedEncodingException e) {
            log.error("Encoding hash data error", e);
        }
        return sb.toString();
    }


    // HMAC SHA512
    private static String hmacSHA512(String key, String data) {
        try {
            Mac hmac = Mac.getInstance("HmacSHA512");
            SecretKeySpec secretKey = new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "HmacSHA512");
            hmac.init(secretKey);
            byte[] bytes = hmac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(2 * bytes.length);
            for (byte b : bytes) sb.append(String.format("%02x", b & 0xff));
            return sb.toString();
        } catch (Exception e) {
            log.error("Error generating HMAC SHA512", e);
            return "";
        }
    }
}
