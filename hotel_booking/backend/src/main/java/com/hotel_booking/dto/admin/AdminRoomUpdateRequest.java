package com.hotel_booking.dto.admin;

import lombok.Data;

/**
 * 管理员端-修改物理房间入参
 */
@Data
public class AdminRoomUpdateRequest {
    private String roomNum;
    private String roomType;
}