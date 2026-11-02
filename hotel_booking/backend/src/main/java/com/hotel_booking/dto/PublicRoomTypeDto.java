package com.hotel_booking.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class PublicRoomTypeDto {
    private String roomType;
    private BigDecimal price;
    private String description;
    private String photo;
    private Integer totalGuests;
}
