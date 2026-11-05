package com.hotel_booking.dto.admin;

import lombok.Data;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;

@Data
public class AdminRoomTypeAddDto {
    private String roomType;
    private BigDecimal price;
    private String description;
    private MultipartFile photo;
    private Integer totalGuests;
}
