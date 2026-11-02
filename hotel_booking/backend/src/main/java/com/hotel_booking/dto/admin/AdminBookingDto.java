package com.hotel_booking.dto.admin;

import com.hotel_booking.model.BookingStatus;
import com.hotel_booking.model.Room;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class AdminBookingDto {
    private Long bookingId;

    // User信息进行部分隐藏
    private String userName;
    private String userLastName;
    private String userEmail;

    private Room room;
    private LocalDate checkInDate;
    private LocalDate checkOutDate;
    private BigDecimal totalPrice;
    private BookingStatus status;
    private String roomTypeSnapshot;
    private BigDecimal roomPriceSnapshot;
}
