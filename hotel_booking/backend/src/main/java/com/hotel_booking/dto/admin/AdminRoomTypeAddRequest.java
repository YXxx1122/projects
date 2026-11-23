package com.hotel_booking.dto.admin;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;

/**
 * 管理员端-新增房型入参
 */
@Data
public class AdminRoomTypeAddRequest {
    @NotBlank(message = "roomType cannot be blank")
    private String roomType;

    @NotNull(message = "price cannot be null")
    private BigDecimal price;

    private String description;

    // 接收前端上传的文件
    @JsonIgnore // 加上这个，告诉 Jackson 别去管这个字段
    private MultipartFile photo;

    @NotNull(message = "totalGuests cannot be null")
    private Integer totalGuests;
}