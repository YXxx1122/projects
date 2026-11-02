package com.hotel_booking.service;

import com.hotel_booking.dto.PublicRoomTypeDto;

import java.util.List;

public interface IPublicService {
    List<PublicRoomTypeDto> getRoomTypes();
}
