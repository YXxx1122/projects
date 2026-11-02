package com.hotel_booking.controller;

import com.hotel_booking.dto.admin.AdminBookingDto;
import com.hotel_booking.service.IAdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/admin")
public class AdminController {
    private final IAdminService adminService;

    @GetMapping("/all_bookings")
    public ResponseEntity<List<AdminBookingDto>> getAllBookings(String currentUserName) {
        List<AdminBookingDto> bookings = adminService.getAllBookings(currentUserName);
        return ResponseEntity.ok(bookings);
    }

    // 房间的CURD
}
