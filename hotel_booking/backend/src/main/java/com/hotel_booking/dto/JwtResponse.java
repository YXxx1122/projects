package com.hotel_booking.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class JwtResponse {
    @NotBlank(message = "message should not be blank")
    private String message;
    private String token;
}
