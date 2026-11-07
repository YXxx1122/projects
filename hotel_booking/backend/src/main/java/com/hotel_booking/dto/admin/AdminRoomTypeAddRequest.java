package com.hotel_booking.dto.admin;

import lombok.Data;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;

/**
 * 管理员端-新增房型入参
 */
@Data
public class AdminRoomTypeAddRequest {
    private String roomType;
    private BigDecimal price;
    private String description;

    // 接收前端上传的文件
    private MultipartFile photo;

    private Integer totalGuests;
}