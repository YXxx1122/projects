package com.hotel_booking.dto.admin;

import com.hotel_booking.model.BookingStatus;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 管理员端-订单详情 DTO
 * 包含用户脱敏信息与房间详情，以及下单时的快照
 */
@Data
public class AdminBookingCheckResponse {
    private Long bookingId;

    // User 信息进行部分隐藏与脱敏
    private String userName;
    private String userLastName;
    private String userEmail;

    // 嵌套房间信息
    private AdminRoomCheckResponse roomDto;

    private LocalDate checkInDate;
    private LocalDate checkOutDate;
    private BigDecimal totalPrice;
    private BookingStatus status;
    private String roomTypeSnapshot;
    private BigDecimal roomPriceSnapshot;
}
