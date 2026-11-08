package com.hotel_booking.service;

import com.hotel_booking.dto.user.UserBookingCheckResponse;
import com.hotel_booking.dto.user.UserBookRoomRequest;
import com.hotel_booking.dto.user.UserRegisterRequest;
import jakarta.validation.Valid;

import java.util.List;

public interface IUserService {
    List<UserBookingCheckResponse> getMyBookings(Long userId);

    void bookRoom(Long userId, @Valid UserBookRoomRequest requestDto);

    void cancelBooking(Long userId, Long bookingId);

    void register(UserRegisterRequest request);
}
