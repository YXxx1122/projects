package com.hotel_booking.dto.admin;

import lombok.Data;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;

/**
 * 管理员端-修改房型入参
 * 不可变字段 roomType 已被剔除；支持局部更新（传了才改）
 */
@Data
public class AdminRoomTypeUpdateRequest {
    private BigDecimal price;
    private String description;
    private MultipartFile photo;
    private Integer totalGuests;
}