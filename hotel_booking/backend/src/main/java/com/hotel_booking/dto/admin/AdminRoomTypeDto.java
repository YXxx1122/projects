package com.hotel_booking.dto.admin;

import jakarta.persistence.Lob;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.sql.Blob;

@Data
public class AdminRoomTypeDto {
    @NotBlank(message = "roomType can not be blank")
    private String roomType;

    @NotNull(message = "price can not be null")
    private BigDecimal price;

    private String description;

    @NotNull(message = "totalGuests can not be null")
    private Integer totalGuests;

    // 如果需要传图片，可以在这里加一个 String 类型的 photo（Base64），不加也可以
    private String photo;
}
