package com.hotel_booking.dto.user;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;

@Data
public class UserBookingRequestDto {
    @NotBlank(message = "roomType cannot be blank")
    private String roomType;

    @NotNull(message = "checkInDate cannot be null")
    @FutureOrPresent(message = "checkInDate must be in the present or future") // 入住日期不能是过去
    private LocalDate checkInDate;

    @NotNull(message = "checkOutDate cannot be null")
    @FutureOrPresent(message = "checkOutDate must be in the present or future")
    private LocalDate checkOutDate;
}