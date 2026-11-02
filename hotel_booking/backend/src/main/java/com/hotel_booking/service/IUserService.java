package com.hotel_booking.service;

import com.hotel_booking.dto.user.UserBookingDto;
import com.hotel_booking.dto.user.UserBookingRequestDto;
import jakarta.validation.Valid;

import java.util.List;

public interface IUserService {
    List<UserBookingDto> getMyBookings(String userName);

    void bookRoom(String currentUsername, @Valid UserBookingRequestDto requestDto);

    void cancelBooking(String currentUserName, Long bookingId);
}
