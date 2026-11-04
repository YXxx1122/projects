package com.hotel_booking.dto.admin;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class AdminRoomTypeAddDto {
    private String roomType;
    private BigDecimal price;
    private String description;
    private String photo;
    private Integer totalGuests;
}
