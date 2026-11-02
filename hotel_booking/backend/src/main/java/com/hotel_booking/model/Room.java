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

    @NotBlank(message = "roomNum call not be blank")
    @Column(nullable = false, unique = true)
    private String roomNum;

    @ManyToOne(fetch = FetchType.EAGER) // 查房间时顺便把房型信息一起查出来
    @JoinColumn(name = "room_type_id", nullable = false)
    private RoomType roomType;

    // 房间是否上架（前台可见/可预订），默认为 false，管理员下架房间就是把它设为 false，软删除
    @Column(nullable = false)
    private Boolean isAvailable = false;

    // 只有当这个 list 为 null 时才可以硬删除
    @JsonIgnore // 避免转 JSON 时死循环
    @OneToMany(mappedBy = "room", fetch = FetchType.LAZY)
    private List<Booking> bookings;
}