package com.hotel_booking.dto.admin;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class AdminRoomTypeUpdateDto {
    private BigDecimal price;
    private String description;
    private String photo;
    private Integer totalGuests;
}
