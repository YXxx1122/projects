package com.hotel_booking.controller;

import com.hotel_booking.dto.admin.*;
import com.hotel_booking.service.IAdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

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

    @GetMapping("/all_room_types")
    public ResponseEntity<List<AdminRoomTypeDto>> getAllRoomTypes(String currentUserName) {
        List<AdminRoomTypeDto> roomTypes = adminService.getAllRoomTypes(currentUserName);
        return ResponseEntity.ok(roomTypes);
    }

    @GetMapping("/all_rooms")
    public ResponseEntity<List<AdminRoomDto>> getAllRooms(String currentUserName) {
        List<AdminRoomDto> rooms = adminService.getAllRooms(currentUserName);
        return ResponseEntity.ok(rooms);
    }

    // 下架物理房间
    @PutMapping("/room/{roomId}/disable")
    public ResponseEntity<String> disableRoom(
            String currentUserName,
            @PathVariable Long roomId) {
        adminService.disableRoom(currentUserName, roomId);
        return ResponseEntity.ok("room disabled successfully.");
    }

    // 下架房型
    @PutMapping("/room_type/{roomTypeId}/disable")
    public ResponseEntity<String> disableRoomType(
            String currentUserName,
            @PathVariable Long roomTypeId) {
        adminService.disableRoomType(currentUserName, roomTypeId);
        return ResponseEntity.ok("roomType disabled successfully.");
    }

    @PutMapping("/room_type/{roomTypeId}/update")
    public ResponseEntity<String> updateRoomType(
            String currentUserName,
            @PathVariable Long roomTypeId,
            @RequestBody AdminRoomTypeUpdateDto dto) {

        adminService.updateRoomType(currentUserName, roomTypeId, dto);
        return ResponseEntity.ok("RoomType updated successfully.");
    }

    @PutMapping("/room/{roomId}/update")
    public ResponseEntity<String> updateRoom(
            String currentUserName,
            @PathVariable Long roomId,
            @RequestBody AdminRoomUpdateDto dto) {

        adminService.updateRoom(currentUserName, roomId, dto);
        return ResponseEntity.ok("Room updated successfully.");
    }

    // 新增房型
    @PostMapping("/room_type/add")
    public ResponseEntity<String> addRoomType(
            String currentUserName,
            @RequestBody AdminRoomTypeAddDto dto) {

        adminService.addRoomType(currentUserName, dto);
        return ResponseEntity.ok("RoomType added successfully.");
    }

    @PostMapping("/room/add")
    public ResponseEntity<String> addRoom(
            String currentUserName,
            @RequestBody AdminRoomAddDto dto) {

        adminService.addRoom(currentUserName, dto);
        return ResponseEntity.ok("RoomType added successfully.");
    }

}
