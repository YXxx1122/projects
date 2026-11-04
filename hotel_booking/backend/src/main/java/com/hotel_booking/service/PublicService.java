package com.hotel_booking.service;

import com.hotel_booking.dto.PublicRoomTypeDto;
import com.hotel_booking.model.RoomType;
import com.hotel_booking.repository.RoomTypeRepository;
import com.hotel_booking.utils.Utils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j // 自动生成 log 对象
@Service
@RequiredArgsConstructor
public class PublicService implements IPublicService {

    private final RoomTypeRepository roomTypeRepository;

    @Override
    public List<PublicRoomTypeDto> getRoomTypes() {
        return roomTypeRepository.findByIsAvailableTrue().stream()
                .map(this::convertToPublicRoomTypeDto)
                .collect(Collectors.toList());
    }

    private PublicRoomTypeDto convertToPublicRoomTypeDto(RoomType roomType) {
        PublicRoomTypeDto dto = new PublicRoomTypeDto();
        dto.setRoomType(roomType.getRoomType());
        dto.setPrice(roomType.getPrice());
        dto.setDescription(roomType.getDescription());
        dto.setTotalGuests(roomType.getTotalGuests());

        // 直接调用工具类，里面已经做好了空判断和异常降级
        String base64Photo = Utils.blobToBase64(roomType.getPhoto());
        dto.setPhoto(base64Photo);

        // 记录是哪个房型图片坏了，可以在工具类返回 null 时在这里补一句日志
        if (roomType.getPhoto() != null && base64Photo == null) {
            log.warn("房型 ID: {} 的图片解析失败，已降级处理", roomType.getId());
        }

        return dto;
    }
}
