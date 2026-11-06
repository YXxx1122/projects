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

    @NotNull(message = "roomPrice cannot be null")
    @Column(nullable = false)
    private BigDecimal price;

    private String description;

    @Lob
    private Blob photo;

    @NotNull(message = "totalGuests cannot be null")
    @Column(nullable = false)
    private Integer totalGuests;

    // 是否上架，默认草稿态（false）
    @Column(nullable = false)
    private Boolean isAvailable = false;

    @JsonIgnore // 避免转 JSON 时死循环
    @OneToMany(mappedBy = "roomType", fetch = FetchType.LAZY)
    private List<Room> rooms;
}
