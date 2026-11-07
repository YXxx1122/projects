package com.hotel_booking.service;

import com.hotel_booking.dto.admin.*;

import java.util.List;

public interface IAdminService {
    List<AdminBookingCheckResponse> getAllBookings(String userName);

    List<AdminRoomTypeCheckResponse> getAllRoomTypes(String userName);

    List<AdminRoomCheckResponse> getAllRooms(String userName);

    void disableRoom(String userName, Long roomId);

    void disableRoomType(String userName, Long roomTypeId);

    void updateRoomType(String userName, Long roomTypeId, AdminRoomTypeUpdateRequest dto);

    void updateRoom(String userName, Long roomId, AdminRoomUpdateRequest dto);

    void addRoomType(String userName, AdminRoomTypeAddRequest dto);

    void addRoom(String userName, AdminRoomAddRequest dto);

    void enableRoom(String userName, Long roomId);

    void enableRoomType(String userName, Long roomTypeId);
}
