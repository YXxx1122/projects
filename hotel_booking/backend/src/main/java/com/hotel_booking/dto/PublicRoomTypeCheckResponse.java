package com.hotel_booking.dto;

import lombok.Data;
import java.math.BigDecimal;

/**
 * 房型公共展示 DTO
 * 用于向前端隔离暴露 Entity，仅提供展示所需的必要字段
 */
@Data
public class PublicRoomTypeCheckResponse {

    private String roomType;

    private BigDecimal price;

    private String description;

    /**
     * 图片的 Base64 编码字符串
     * 数据库中的 Blob 字段在 Service 层会被转换为此格式，无图或解析失败时为 null
     */
    private String photo;

    private Integer totalGuests;
}