package com.hotel_booking.service;

import com.hotel_booking.dto.user.UserBookingCheckResponse;
import com.hotel_booking.dto.user.UserBookRoomRequest;
import jakarta.validation.Valid;

import java.util.List;

public interface IUserService {
    List<UserBookingCheckResponse> getMyBookings(String userName);

    void bookRoom(String username, @Valid UserBookRoomRequest requestDto);

    void cancelBooking(String userName, Long bookingId);
}
