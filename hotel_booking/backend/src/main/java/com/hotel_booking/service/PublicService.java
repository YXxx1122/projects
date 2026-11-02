package com.hotel_booking.service;

import com.hotel_booking.dto.PublicRoomTypeDto;
import com.hotel_booking.model.RoomType;
import com.hotel_booking.repository.RoomTypeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.sql.SQLException;
import java.util.Base64;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j // 自动生成 log 对象
@Service
@RequiredArgsConstructor
public class PublicService implements IPublicService {

    private final RoomTypeRepository roomTypeRepository;

    @Override
    public List<PublicRoomTypeDto> getRoomTypes() {
        List<RoomType> roomTypes = roomTypeRepository.findByIsAvailableTrue().stream()

        // 使用 Stream 流，把每个实体转成 DTO，最后收集成 List
        return roomTypes.stream()
                .map(this::convertToPublicRoomTypeDto)
                .collect(Collectors.toList());
    }

    private PublicRoomTypeDto convertToPublicRoomTypeDto(RoomType roomType) {
        PublicRoomTypeDto dto = new PublicRoomTypeDto();
        dto.setRoomType(roomType.getRoomType());
        dto.setPrice(roomType.getPrice());
        dto.setDescription(roomType.getDescription());
        dto.setTotalGuests(roomType.getTotalGuests());

        if (roomType.getPhoto() != null) {
            try {
                byte[] bytes = roomType.getPhoto().getBytes(1, (int) roomType.getPhoto().length());
                dto.setPhoto(Base64.getEncoder().encodeToString(bytes));
            } catch (SQLException e) {
                // 1. 记录详细的错误日志，方便排查
                log.error("房间图片转换失败，RoomType ID: {}, 异常信息: {}",
                        roomType.getId(), e.getMessage(), e);
                // 2. 优雅降级：不抛出异常，只是不给前端返回图片
                dto.setPhoto(null);
            }
        } else {
            dto.setPhoto(null);
        }

        return dto;
    }
}
