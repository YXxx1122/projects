package com.hotel_booking.dto.admin;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 管理员端-房型详情 DTO
 * 包含上下架状态，且图片已被转化为 Base64 字符串
 */
@Data
public class AdminRoomTypeCheckResponse {
    private Long id;
    private String roomType;
    private BigDecimal price;
    private String description;
    private String photo;
    private Integer totalGuests;
    private Boolean isAvailable;
}