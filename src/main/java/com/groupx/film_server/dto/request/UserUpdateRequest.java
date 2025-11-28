package com.groupx.film_server.dto.request;

import lombok.Data;

/**
 * UserUpdateRequest - dữ liệu cập nhật hồ sơ người dùng
 *
 * Trường nào không truyền thì giữ nguyên giá trị cũ.
 * Section: REQUEST DTO
 */
@Data
public class UserUpdateRequest {
    private String displayName;
    private String avatarURL;
    private String bio;
    private String address;
    private String sex;
}
