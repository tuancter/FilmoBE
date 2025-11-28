package com.groupx.film_server.exception;

import com.groupx.film_server.dto.response.ApiResponse;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.stream.Collectors;

/**
 * GlobalExceptionHandler - Xử lý tập trung tất cả các exception trong ứng dụng.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    /** Xử lý AppException (do service ném ra) */
    @ExceptionHandler(AppException.class)
    public ResponseEntity<ApiResponse<Object>> handleAppException(AppException ex) {
        return ResponseEntity
                .status(ex.getStatus())
                .body(ApiResponse.error(ex.getMessage()));
    }

    /** Xử lý lỗi đăng nhập sai thông tin */
    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ApiResponse<Object>> handleBadCredentials(BadCredentialsException ex) {
        return ResponseEntity
                .status(HttpStatus.UNAUTHORIZED)
                .body(ApiResponse.error("Sai thông tin đăng nhập"));
    }

    /** Xử lý lỗi không tìm thấy entity */
    @ExceptionHandler(EntityNotFoundException.class)
    public ResponseEntity<ApiResponse<Object>> handleNotFound(EntityNotFoundException ex) {
        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(ApiResponse.error(ex.getMessage()));
    }

    /** Xử lý lỗi validate @Valid trong request body */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Object>> handleValidation(MethodArgumentNotValidException ex) {
        String errors = ex.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining("; "));
        return ResponseEntity
                .badRequest()
                .body(ApiResponse.error(errors));
    }

    /** Xử lý lỗi thiếu query param (vd: thiếu slug, lang, type...) */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiResponse<Object>> handleMissingParam(MissingServletRequestParameterException ex) {
        String paramName = ex.getParameterName();
        String msg = "Thiếu tham số bắt buộc: " + paramName;
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.error(msg));
    }

    /**
     * Xử lý lỗi khi truyền sai kiểu dữ liệu (ví dụ enum sai giá trị hoặc param sai format)
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiResponse<Object>> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        String paramName = ex.getName();
        Class<?> requiredType = ex.getRequiredType();
        String msg;

        if (requiredType != null && requiredType.isEnum()) {
            // Lấy tất cả các giá trị hợp lệ của enum
            Object[] enumConstants = requiredType.getEnumConstants();
            String validValues = java.util.Arrays.stream(enumConstants)
                    .map(Object::toString)
                    .collect(Collectors.joining(", "));
            msg = String.format("Giá trị không hợp lệ cho tham số '%s'. Giá trị hợp lệ: [%s]", paramName, validValues);
        } else {
            String typeName = requiredType != null ? requiredType.getSimpleName() : "unknown";
            msg = String.format("Giá trị không hợp lệ cho tham số '%s'. Phải là kiểu: %s", paramName, typeName);
        }

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.error(msg));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Object>> handleJsonParseError(HttpMessageNotReadableException ex) {
        String msg = "Dữ liệu gửi lên không hợp lệ hoặc sai định dạng (ví dụ: enum không tồn tại)";

        // Thử lấy tên enum và các giá trị hợp lệ (nếu có)
        Throwable cause = ex.getCause();
        if (cause != null && cause.getMessage() != null && cause.getMessage().contains("from String value")) {
            // cố gắng trích enum và giá trị sai từ message của Jackson
            // ví dụ: "Cannot deserialize value of type `com.groupx.film_server.enums.Status` from String \"abc\""
            String message = cause.getMessage();
            String enumName = null;
            try {
                int start = message.indexOf("`") + 1;
                int end = message.indexOf("`", start + 1);
                if (start > 0 && end > start) {
                    enumName = message.substring(start, end);
                    Class<?> enumClass = Class.forName(enumName);
                    if (enumClass.isEnum()) {
                        Object[] validValues = enumClass.getEnumConstants();
                        String validStr = java.util.Arrays.stream(validValues)
                                .map(Object::toString)
                                .collect(Collectors.joining(", "));
                        msg = String.format("Giá trị enum không hợp lệ. Hợp lệ: [%s]", validStr);
                    }
                }
            } catch (Exception ignore) {
                // fallback nếu không parse được tên enum
            }
        }

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.error(msg));
    }

    /** Xử lý lỗi khi client hủy upload (đóng kết nối sớm) */
    @ExceptionHandler(org.apache.catalina.connector.ClientAbortException.class)
    public void handleClientAbort(org.apache.catalina.connector.ClientAbortException ex) {
        System.out.println("Client đã hủy upload – bỏ qua lỗi này.");
        // Không trả ResponseEntity vì client đã đóng kết nối
    }

    /** Xử lý lỗi multipart khi nguyên nhân là client hủy upload */
    @ExceptionHandler(org.springframework.web.multipart.MultipartException.class)
    public void handleMultipartException(org.springframework.web.multipart.MultipartException ex) {
        Throwable cause = ex.getCause();

        if (cause instanceof org.apache.catalina.connector.ClientAbortException) {
            System.out.println("Client hủy multipart upload – bỏ qua lỗi này.");
            return; // không trả response
        }

        // Nếu không phải lỗi do client hủy upload thì ném lại cho handler khác
        throw ex;
    }

    /** Xử lý các lỗi chưa được khai báo cụ thể khác */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Object>> handleOther(Exception ex) {
        ex.printStackTrace(); // giữ lại log debug server-side
        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("Lỗi server nội bộ"));
    }
}
