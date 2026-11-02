package com.hotel_booking.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "bookings")
public class Booking {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    private Long bookingId;

    // 关联下单的 User
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    // 关联预订的 Room
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "room_id", nullable = false)
    private Room room;

    @NotNull(message = "checkInDate can not be blank")
    @Column(nullable = false)
    private LocalDate checkInDate;

    @NotNull(message = "checkOutDate can not be blank")
    @Column(nullable = false)
    private LocalDate checkOutDate;

    @NotNull(message = "totalPrice can not be null")
    @Column(nullable = false)
    private BigDecimal totalPrice;

    // 使用枚举作为状态
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BookingStatus status;

    // 下单时的房间快照（防止以后房间信息被修改或删除，导致历史订单数据错乱）
    @Column(nullable = false)
    private String roomTypeSnapshot;

    @Column(nullable = false)
    private BigDecimal roomPriceSnapshot;
}
