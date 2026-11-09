package com.hotel_booking.service;

import com.hotel_booking.dto.admin.*;

import java.util.List;

public interface IAdminService {
    List<AdminBookingCheckResponse> getAllBookings();

    List<AdminRoomTypeCheckResponse> getAllRoomTypes();

    List<AdminRoomCheckResponse> getAllRooms();

    void disableRoom(Long adminId, Long roomId);

    void disableRoomType(Long adminId, Long roomTypeId);

    void updateRoomType(Long adminId, Long roomTypeId, AdminRoomTypeUpdateRequest dto);

    void updateRoom(Long adminId, Long roomId, AdminRoomUpdateRequest dto);

    void addRoomType(Long adminId, AdminRoomTypeAddRequest dto);

    void addRoom(Long adminId, AdminRoomAddRequest dto);

    void enableRoom(Long adminId, Long roomId);

    void enableRoomType(Long adminId, Long roomTypeId);

    void checkInBooking(Long adminId, Long bookingId);

    void completedBooking(Long adminId, Long bookingId);
}
