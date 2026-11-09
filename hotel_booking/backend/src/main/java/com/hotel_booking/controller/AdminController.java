package com.hotel_booking.controller;

import com.hotel_booking.dto.admin.*;
import com.hotel_booking.security.admin.HotelAdminDetails;
import com.hotel_booking.service.IAdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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
    @GetMapping("/all_bookings")
    public ResponseEntity<List<AdminBookingCheckResponse>> getAllBookings() {
        List<AdminBookingCheckResponse> bookings = adminService.getAllBookings();
        return ResponseEntity.ok(bookings);
    }

    // ==================== 房型管理 ====================

    /**
     * 获取所有房型（包含已下架）
     */
    @GetMapping("/all_room_types")
    public ResponseEntity<List<AdminRoomTypeCheckResponse>> getAllRoomTypes() {
        List<AdminRoomTypeCheckResponse> roomTypes = adminService.getAllRoomTypes();
        return ResponseEntity.ok(roomTypes);
    }

    /**
     * 新增房型
     */
    @PostMapping("/room_type/add")
    public ResponseEntity<String> addRoomType(
            @AuthenticationPrincipal HotelAdminDetails adminDetails,
            @ModelAttribute AdminRoomTypeAddRequest dto) {
        adminService.addRoomType(adminDetails.getId(), dto);
        return ResponseEntity.ok("RoomType added successfully.");
    }

    /**
     * 修改房型（局部更新）
     */
    @PostMapping("/room_type/update/{roomTypeId}")
    public ResponseEntity<String> updateRoomType(
            @AuthenticationPrincipal HotelAdminDetails adminDetails,
            @PathVariable Long roomTypeId,
            @ModelAttribute AdminRoomTypeUpdateRequest dto) {

        adminService.updateRoomType(adminDetails.getId(), roomTypeId, dto);
        return ResponseEntity.ok("RoomType updated successfully.");
    }

    /**
     * 上架房型
     */
    @PutMapping("/room_type/enable/{roomTypeId}")
    public ResponseEntity<String> enableRoomType(
            @AuthenticationPrincipal HotelAdminDetails adminDetails,
            @PathVariable Long roomTypeId) {
        adminService.enableRoomType(adminDetails.getId(), roomTypeId);
        return ResponseEntity.ok("roomType enabled successfully.");
    }

    /**
     * 下架房型
     */
    @PutMapping("/room_type/disable/{roomTypeId}")
    public ResponseEntity<String> disableRoomType(
            @AuthenticationPrincipal HotelAdminDetails adminDetails,
            @PathVariable Long roomTypeId) {
        adminService.disableRoomType(adminDetails.getId(), roomTypeId);
        return ResponseEntity.ok("roomType disabled successfully.");
    }

    // ==================== 物理房间管理 ====================

    /**
     * 获取所有物理房间（包含已下架）
     */
    @GetMapping("/all_rooms")
    public ResponseEntity<List<AdminRoomCheckResponse>> getAllRooms() {
        List<AdminRoomCheckResponse> rooms = adminService.getAllRooms();
        return ResponseEntity.ok(rooms);
    }

    /**
     * 新增物理房间
     */
    @PostMapping("/room/add")
    public ResponseEntity<String> addRoom(
            @AuthenticationPrincipal HotelAdminDetails adminDetails,
            @RequestBody AdminRoomAddRequest dto) {
        adminService.addRoom(adminDetails.getId(), dto);
        return ResponseEntity.ok("Room added successfully.");
    }

    /**
     * 修改物理房间（局部更新）
     */
    @PostMapping("/room/update/{roomId}")
    public ResponseEntity<String> updateRoom(
            @AuthenticationPrincipal HotelAdminDetails adminDetails,
            @PathVariable Long roomId,
            @RequestBody AdminRoomUpdateRequest dto) {
        adminService.updateRoom(adminDetails.getId(), roomId, dto);
        return ResponseEntity.ok("Room updated successfully.");
    }

    /**
     * 上架物理房间（会联动上架房型）
     */
    @PutMapping("/room/enable/{roomId}")
    public ResponseEntity<String> enableRoom(
            @AuthenticationPrincipal HotelAdminDetails adminDetails,
            @PathVariable Long roomId) {
        adminService.enableRoom(adminDetails.getId(), roomId);
        return ResponseEntity.ok("room enabled successfully.");
    }

    /**
     * 下架物理房间
     */
    @PutMapping("/room/disable/{roomId}")
    public ResponseEntity<String> disableRoom(
            @AuthenticationPrincipal HotelAdminDetails adminDetails,
            @PathVariable Long roomId) {
        adminService.disableRoom(adminDetails.getId(), roomId);
        return ResponseEntity.ok("room disabled successfully.");
    }

    /**
     * 更改订单状态pending -> check_in
     */
    @PutMapping("/booking/check_in/{bookingId}")
    public ResponseEntity<String> checkInBooking(
            @AuthenticationPrincipal HotelAdminDetails adminDetails,
            @PathVariable Long bookingId) {
        adminService.checkInBooking(adminDetails.getId(), bookingId);
        return ResponseEntity.ok("booking check in successfully.");
    }

    /**
     * 更改订单状态 check_in -> completed
     */
    @PutMapping("/booking/completed/{bookingId}")
    public ResponseEntity<String> completedBooking(
            @AuthenticationPrincipal HotelAdminDetails adminDetails,
            @PathVariable Long bookingId) {
        adminService.completedBooking(adminDetails.getId(), bookingId);
        return ResponseEntity.ok("booking completed successfully.");
    }
}