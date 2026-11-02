package com.hotel_booking.dto.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public class AdminRoomDto {
    @NotBlank(message = "Room number cannot be blank")
    private String roomNum;

    @NotNull(message = "Room type id cannot be null")
    private Long roomTypeId;
}
