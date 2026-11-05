package com.hotel_booking.service;

import com.hotel_booking.dto.admin.*;

import java.util.List;

public interface IAdminService {
    List<AdminBookingDto> getAllBookings(String userName);

    List<AdminRoomTypeDto> getAllRoomTypes(String userName);

    List<AdminRoomDto> getAllRooms(String userName);

    void disableRoom(String userName, Long roomId);

    void disableRoomType(String userName, Long roomTypeId);

    void updateRoomType(String userName, Long roomTypeId, AdminRoomTypeUpdateDto dto);

    void updateRoom(String userName, Long roomId, AdminRoomUpdateDto dto);

    void addRoomType(String userName, AdminRoomTypeAddDto dto);

    void addRoom(String userName, AdminRoomAddDto dto);

    void enableRoom(String userName, Long roomId);

    void enableRoomType(String userName, Long roomTypeId);
}
