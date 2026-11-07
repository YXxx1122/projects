package com.hotel_booking.dto.user;

import com.hotel_booking.model.BookingStatus;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class UserBookingCheckResponse {
    private Long id;
    private LocalDate checkInDate;
    private LocalDate checkOutDate;
    private BigDecimal totalPrice;
    private BookingStatus status;
    private String roomTypeSnapshot;
    private BigDecimal roomPriceSnapshot;
}
