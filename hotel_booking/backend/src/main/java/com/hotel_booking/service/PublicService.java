package com.hotel_booking.service;

import com.hotel_booking.dto.PublicRoomTypeCheckResponse;
import com.hotel_booking.model.RoomType;
import com.hotel_booking.repository.RoomTypeRepository;
import com.hotel_booking.utils.Utils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class PublicService implements IPublicService {

    private final RoomTypeRepository roomTypeRepository;

    @Override
    public List<PublicRoomTypeCheckResponse> getRoomTypes() {
        return roomTypeRepository.findByIsAvailableTrue().stream()
                .map(this::convertToPublicRoomTypeDto)
                .collect(Collectors.toList());
    }

    private PublicRoomTypeCheckResponse convertToPublicRoomTypeDto(RoomType roomType) {
        PublicRoomTypeCheckResponse dto = new PublicRoomTypeCheckResponse();
        dto.setRoomType(roomType.getRoomType());
        dto.setPrice(roomType.getPrice());
        dto.setDescription(roomType.getDescription());
        dto.setTotalGuests(roomType.getTotalGuests());

        // 直接调用工具类，内部已处理空判断与异常降级
        String base64Photo = Utils.blobToBase64(roomType.getPhoto());
        dto.setPhoto(base64Photo);

        // 记录降级日志：只有当原图存在，但解析失败时才警告
        if (roomType.getPhoto() != null && base64Photo == null) {
            log.warn("房型 ID: {} 的图片解析失败，已降级处理", roomType.getId());
        }

        return dto;
    }
}
