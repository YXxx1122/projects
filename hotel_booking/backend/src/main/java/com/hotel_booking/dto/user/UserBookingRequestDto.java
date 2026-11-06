package com.hotel_booking.dto.user;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;

/**
 * 用户预订房间的入参 DTO
 */
@Data
public class UserBookingRequestDto {

    @NotBlank(message = "roomType cannot be blank")
    private String roomType;

    @NotNull(message = "checkInDate cannot be null")
    @FutureOrPresent(message = "checkInDate must be in the present or future")
    private LocalDate checkInDate;

    @NotNull(message = "checkOutDate cannot be null")
    @FutureOrPresent(message = "checkOutDate must be in the present or future")
    private LocalDate checkOutDate;
}