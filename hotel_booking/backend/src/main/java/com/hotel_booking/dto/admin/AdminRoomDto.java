package com.hotel_booking.dto.admin;

import lombok.Data;

/**
 * 管理员端-物理房间 DTO
 * 嵌套了房型信息，且包含下架状态（isAvailable）
 */
@Data
public class AdminRoomDto {
    private Long id;
    private String roomNum;
    private AdminRoomTypeDto roomTypeDto;
    private Boolean isAvailable;
}