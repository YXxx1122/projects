package com.hotel_booking.service;

import com.hotel_booking.dto.admin.AdminBookingDto;

import java.util.List;

public interface IAdminService {
    List<AdminBookingDto> getAllBookings(String currentUserName);
}
