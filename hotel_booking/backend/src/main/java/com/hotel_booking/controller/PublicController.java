package com.hotel_booking.controller;

import com.hotel_booking.dto.PublicRoomTypeCheckResponse;
import com.hotel_booking.service.IPublicService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/public")
public class PublicController {

    private final IPublicService publicService;

    @GetMapping("/room_types")
    public ResponseEntity<List<PublicRoomTypeCheckResponse>> getRoomTypes() {
        return ResponseEntity.ok(publicService.getRoomTypes());
    }
}
