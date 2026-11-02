package com.hotel_booking.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import org.hibernate.annotations.NaturalId;

import java.math.BigDecimal;
import java.sql.Blob;
import java.util.List;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "room_types")
public class RoomType {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    private Long id;

    @NaturalId
    @Column(nullable = false, unique = true)
    private String roomType;

    @NotNull(message = "roomPrice can not be null")
    @Column(nullable = false)
    private BigDecimal price;

    private String description;

    @Lob
    private Blob photo;

    @NotNull(message = "totalGuests can not be blank")
    @Column(nullable = false)
    private Integer totalGuests;

    // 房间类型是否上架（前台可见/可预订），默认为 false，管理员下架房间就是把它设为 false，软删除
    @Column(nullable = false)
    private Boolean isAvailable = false;

    // 只有当这个 list 为 null 时才可以硬删除
    @JsonIgnore // 避免转 JSON 时死循环
    @OneToMany(mappedBy = "roomType", fetch = FetchType.LAZY)
    private List<Room> rooms;
}
