package com.hotel_booking.controller;

import com.hotel_booking.dto.user.UserBookingDto;
import com.hotel_booking.dto.user.UserBookingRequestDto;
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

//    @GetMapping("/my_bookings")
//    public ResponseEntity<List<BookingDto>> getMyBookings(Authentication authentication) {
//
//        // authentication.getName() 会直接从 JWT Token 中解析出 username
//         String currentUsername = authentication.getName();
//        // 调用 Service，把当前用户名传进去
//        List<BookingDto> bookings = userService.getMyBookings(currentUserName);
//
//        return ResponseEntity.ok(bookings);
//    }

    @GetMapping("/my_bookings/{currentUserName}")
    public ResponseEntity<List<UserBookingDto>> getMyBookings(@PathVariable String currentUserName) {

        List<UserBookingDto> bookings = userService.getMyBookings(currentUserName);
        return ResponseEntity.ok(bookings);
    }

//    @PostMapping("/bookings")
//    public ResponseEntity<String> bookRoom(
//            @Valid @RequestBody BookingRequestDto requestDto,
//            Authentication authentication) {
//
//        // JWT 接入后的标准写法：
//        String currentUsername = authentication.getName();
//        // 调用 Service 层处理复杂的业务逻辑
//        userService.bookRoom(currentUsername, requestDto);
//
//        return ResponseEntity.ok("房间预订成功！");
//    }

    @PostMapping("/book_room/{currentUserName}")
    public ResponseEntity<String> bookRoom(
            @PathVariable String currentUserName,
            @Valid UserBookingRequestDto requestDto) {

        userService.bookRoom(currentUserName, requestDto);
        return ResponseEntity.ok("booking processed successfully");
    }

    @PutMapping("/cancel_booking/{bookingId}/{currentUserName}")
    public ResponseEntity<String> cancelBooking(
            @PathVariable String currentUserName,
            @PathVariable Long bookingId) {

        userService.cancelBooking(currentUserName, bookingId);
        return ResponseEntity.ok("booking cancelled successfully");
    }
}
