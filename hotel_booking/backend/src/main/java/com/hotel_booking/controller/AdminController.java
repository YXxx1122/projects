package com.hotel_booking.controller;

import com.hotel_booking.dto.admin.*;
import com.hotel_booking.service.IAdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/admin")
@PreAuthorize("hasRole('ADMIN')") // 整个类都需要 ADMIN 权限
public class AdminController {

    private final IAdminService adminService;

    // ==================== 订单管理 ====================

    /**
     * 查看全站所有订单
     */
    @GetMapping("/all_bookings/{currentUserName}")
    public ResponseEntity<List<AdminBookingCheckResponse>> getAllBookings(
            @PathVariable String currentUserName) {
        List<AdminBookingCheckResponse> bookings = adminService.getAllBookings(currentUserName);
        return ResponseEntity.ok(bookings);
    }

    // ==================== 房型管理 ====================

    /**
     * 获取所有房型（包含已下架）
     */
    @GetMapping("/all_room_types/{currentUserName}")
    public ResponseEntity<List<AdminRoomTypeCheckResponse>> getAllRoomTypes(
            @PathVariable String currentUserName) {
        List<AdminRoomTypeCheckResponse> roomTypes = adminService.getAllRoomTypes(currentUserName);
        return ResponseEntity.ok(roomTypes);
    }

    /**
     * 新增房型
     */
    @PostMapping("/room_type/add/{currentUserName}")
    public ResponseEntity<String> addRoomType(
            @PathVariable String currentUserName,
            AdminRoomTypeAddRequest dto) {
        adminService.addRoomType(currentUserName, dto);
        return ResponseEntity.ok("RoomType added successfully.");
    }

    /**
     * 修改房型（局部更新）
     */
    @PostMapping("/room_type/{roomTypeId}/update/{currentUserName}")
    public ResponseEntity<String> updateRoomType(
            @PathVariable String currentUserName,
            @PathVariable Long roomTypeId,
            AdminRoomTypeUpdateRequest dto) {
        adminService.updateRoomType(currentUserName, roomTypeId, dto);
        return ResponseEntity.ok("RoomType updated successfully.");
    }

    /**
     * 上架房型
     */
    @PutMapping("/room_type/{roomTypeId}/enable/{currentUserName}")
    public ResponseEntity<String> enableRoomType(
            @PathVariable String currentUserName,
            @PathVariable Long roomTypeId) {
        adminService.enableRoomType(currentUserName, roomTypeId);
        return ResponseEntity.ok("roomType enabled successfully.");
    }

    /**
     * 下架房型
     */
    @PutMapping("/room_type/{roomTypeId}/disable/{currentUserName}")
    public ResponseEntity<String> disableRoomType(
            @PathVariable String currentUserName,
            @PathVariable Long roomTypeId) {
        adminService.disableRoomType(currentUserName, roomTypeId);
        return ResponseEntity.ok("roomType disabled successfully.");
    }

    // ==================== 物理房间管理 ====================

    /**
     * 获取所有物理房间（包含已下架）
     */
    @GetMapping("/all_rooms/{currentUserName}")
    public ResponseEntity<List<AdminRoomCheckResponse>> getAllRooms(
            @PathVariable String currentUserName) {
        List<AdminRoomCheckResponse> rooms = adminService.getAllRooms(currentUserName);
        return ResponseEntity.ok(rooms);
    }

    /**
     * 新增物理房间
     */
    @PostMapping("/room/add/{currentUserName}")
    public ResponseEntity<String> addRoom(
            @PathVariable String currentUserName,
            AdminRoomAddRequest dto) {
        adminService.addRoom(currentUserName, dto);
        return ResponseEntity.ok("Room added successfully.");
    }

    /**
     * 修改物理房间（局部更新）
     */
    @PostMapping("/room/{roomId}/update/{currentUserName}")
    public ResponseEntity<String> updateRoom(
            @PathVariable String currentUserName,
            @PathVariable Long roomId,
            AdminRoomUpdateRequest dto) {
        adminService.updateRoom(currentUserName, roomId, dto);
        return ResponseEntity.ok("Room updated successfully.");
    }

    /**
     * 上架物理房间（会联动上架房型）
     */
    @PutMapping("/room/{roomId}/enable/{currentUserName}")
    public ResponseEntity<String> enableRoom(
            @PathVariable String currentUserName,
            @PathVariable Long roomId) {
        adminService.enableRoom(currentUserName, roomId);
        return ResponseEntity.ok("room enabled successfully.");
    }

    /**
     * 下架物理房间
     */
    @PutMapping("/room/{roomId}/disable/{currentUserName}")
    public ResponseEntity<String> disableRoom(
            @PathVariable String currentUserName,
            @PathVariable Long roomId) {
        adminService.disableRoom(currentUserName, roomId);
        return ResponseEntity.ok("room disabled successfully.");
    }
}