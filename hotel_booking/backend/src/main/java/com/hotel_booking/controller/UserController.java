package com.hotel_booking.controller;

import com.hotel_booking.dto.user.UserBookingCheckResponse;
import com.hotel_booking.dto.user.UserBookRoomRequest;
import com.hotel_booking.service.IUserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/user")
public class UserController {

    private final IUserService userService;

    /**
     * 1. 获取当前用户的所有订单
     */
    @GetMapping("/my_bookings/{currentUserName}")
    public ResponseEntity<List<UserBookingCheckResponse>> getMyBookings(
            @PathVariable String currentUserName) {
        List<UserBookingCheckResponse> bookings = userService.getMyBookings(currentUserName);
        return ResponseEntity.ok(bookings);
    }

    /**
     * 2. 预订房间
     * 注意：这里使用 @Valid 校验 DTO，但没有 @RequestBody，说明测试阶段支持 form-data 或 param 传参
     */
    @PostMapping("/book_room/{currentUserName}")
    public ResponseEntity<String> bookRoom(
            @PathVariable String currentUserName,
            @Valid UserBookRoomRequest requestDto) {

        userService.bookRoom(currentUserName, requestDto);
        return ResponseEntity.ok("booking processed successfully");
    }

    /**
     * 3. 取消订单
     */
    @PutMapping("/cancel_booking/{bookingId}/{currentUserName}")
    public ResponseEntity<String> cancelBooking(
            @PathVariable String currentUserName,
            @PathVariable Long bookingId) {

        userService.cancelBooking(currentUserName, bookingId);
        return ResponseEntity.ok("booking cancelled successfully");
    }
}
