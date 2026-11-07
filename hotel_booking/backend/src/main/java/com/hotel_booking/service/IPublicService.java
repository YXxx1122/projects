package com.hotel_booking.service;

import com.hotel_booking.dto.PublicRoomTypeCheckResponse;

import java.util.List;

public interface IPublicService {
    List<PublicRoomTypeCheckResponse> getRoomTypes();
}
