package com.hotel_booking.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

import java.util.List;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "rooms")
public class Room {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    private Long id;

    @NotBlank(message = "roomNum cannot be blank")
    @Column(nullable = false, unique = true)
    private String roomNum;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "room_type_id", nullable = false)
    private RoomType roomType;

    // 是否上架，默认草稿态（false）
    @Column(nullable = false)
    private Boolean isAvailable = false;

    @JsonIgnore // 避免转 JSON 时死循环
    @OneToMany(mappedBy = "room", fetch = FetchType.LAZY)
    private List<Booking> bookings;

    @Version
    @Setter(AccessLevel.NONE) // 防止外部手动乱改版本号
    private Integer version; // MySQL 乐观锁防超卖
}