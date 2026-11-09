package com.hotel_booking.controller;

import com.hotel_booking.dto.user.UserBookingCheckResponse;
import com.hotel_booking.dto.user.UserBookRoomRequest;
import com.hotel_booking.dto.user.UserRegisterRequest;
import com.hotel_booking.security.user.HotelUserDetails;
import com.hotel_booking.service.IUserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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
    @GetMapping("/my_bookings")
    public ResponseEntity<List<UserBookingCheckResponse>> getMyBookings(
            @AuthenticationPrincipal HotelUserDetails userDetails) {
        List<UserBookingCheckResponse> bookings = userService.getMyBookings(userDetails.getId());
        return ResponseEntity.ok(bookings);
    }

    /**
     * 2. 预订房间
     * 注意：这里使用 @Valid 校验 DTO，但没有 @RequestBody，说明测试阶段支持 form-data 或 param 传参
     */
    @PostMapping("/book_room")
    public ResponseEntity<String> bookRoom(
            @AuthenticationPrincipal HotelUserDetails userDetails,
            @Valid @RequestBody UserBookRoomRequest requestDto) {

        userService.bookRoom(userDetails.getId(), requestDto);
        return ResponseEntity.ok("booking processed successfully");
    }

    /**
     * 3. 取消订单
     */
    @PutMapping("/cancel_booking/{bookingId}")
    public ResponseEntity<String> cancelBooking(
            @AuthenticationPrincipal HotelUserDetails userDetails,
            @PathVariable Long bookingId) {

        userService.cancelBooking(userDetails.getId(), bookingId);
        return ResponseEntity.ok("booking cancelled successfully");
    }

    /**
     * 4. 用户注册
     */
    @PostMapping("/register")
    public ResponseEntity<String> register(@Valid @RequestBody UserRegisterRequest request) {
        userService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED).body("User register succeed");
    }
}
