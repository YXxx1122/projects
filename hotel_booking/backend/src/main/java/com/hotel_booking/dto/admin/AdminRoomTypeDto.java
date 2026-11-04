package com.hotel_booking.dto.admin;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class AdminRoomTypeDto {
    private Long id;
    private String roomType;
    private BigDecimal price;
    private String description;
    private String photo;
    private Integer totalGuests;
    private Boolean isAvailable;
}
