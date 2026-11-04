package com.hotel_booking.dto.admin;

import lombok.Data;

@Data
public class AdminRoomDto {
    private Long id;
    private String roomNum;
    private AdminRoomTypeDto roomTypeDto;
    private Boolean isAvailable;
}
