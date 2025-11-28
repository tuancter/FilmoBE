package com.groupx.film_server.service;

import java.io.IOException;
import java.util.UUID;

/**
 * Service phục vụ việc truy cập luồng phát HLS theo quyền subscription của user.
 */
public interface StreamService {
    /**
     * Đọc và lọc nội dung master.m3u8 tương ứng với phim và user.
     *
     * @param slug   slug phim
     * @param userId userId người xem (truyền qua request param)
     * @return nội dung file master.m3u8 sau khi lọc
     */
    String getFilteredMasterM3u8(String slug, java.util.UUID userId) throws IOException;
}
