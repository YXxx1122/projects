package com.hotel_booking.service;

import com.hotel_booking.dto.admin.AdminBookingDto;
import com.hotel_booking.exception.UserNotFoundException;
import com.hotel_booking.model.Admin;
import com.hotel_booking.model.Booking;
import com.hotel_booking.repository.AdminRepository;
import com.hotel_booking.repository.BookingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j // 自动生成 log 对象
@Service
@RequiredArgsConstructor
public class AdminService implements IAdminService {

    private final AdminRepository adminRepository;
    private final BookingRepository bookingRepository;

    @Override
    public List<AdminBookingDto> getAllBookings(String userName) {
        // 1. 先根据 userName 查出对应的 Admin 实体
        // ⚠️ 注意：这里用 orElseThrow，如果前端传的 Token 里的用户名在数据库找不到，直接抛异常
        Admin admin = adminRepository.findByUserName(userName)
                .orElseThrow(() -> new UserNotFoundException("admin does not exist or login expired"));

        // 2. 根据查出来的 user 的 id，去 Booking 表查订单
        List<Booking> bookings = bookingRepository.findAll();

        // 3. 把查出来的 Booking 实体列表，转成 BookingDto 列表返回给前端
        return bookings.stream()
                .map(this::convertToAdminBookingDto)
                .collect(Collectors.toList());
    }

    private AdminBookingDto convertToAdminBookingDto(Booking booking) {

        AdminBookingDto adminBookingDto = new AdminBookingDto();
        adminBookingDto.setBookingId(booking.getBookingId());

        // User
        adminBookingDto.setUserName(booking.getUser().getUserName());
        adminBookingDto.setUserLastName(booking.getUser().getLastName());
        adminBookingDto.setUserEmail(booking.getUser().getEmail());

        adminBookingDto.setRoom(booking.getRoom());
        adminBookingDto.setCheckInDate(booking.getCheckInDate());
        adminBookingDto.setCheckOutDate(booking.getCheckOutDate());
        adminBookingDto.setTotalPrice(booking.getTotalPrice());
        adminBookingDto.setStatus(booking.getStatus());
        adminBookingDto.setRoomTypeSnapshot(booking.getRoomTypeSnapshot());
        adminBookingDto.setRoomPriceSnapshot(booking.getRoomPriceSnapshot());

        return adminBookingDto;
    }
}
