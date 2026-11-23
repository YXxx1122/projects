package com.hotel_booking.dto.admin;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 管理员端-新增物理房间入参
 */
@Data
public class AdminRoomAddRequest {
    @NotBlank(message = "roomNum cannot be blank")
    private String roomNum;
    @NotBlank(message = "roomType cannot be blank")
    private String roomType;
}