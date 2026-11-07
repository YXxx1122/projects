package com.hotel_booking.dto.admin;

import lombok.Data;

/**
 * 管理员端-新增物理房间入参
 */
@Data
public class AdminRoomAddRequest {
    private String roomNum;
    private String roomType;
}