package com.hotel_booking.service;

import com.hotel_booking.dto.admin.*;
import com.hotel_booking.model.Admin;
import com.hotel_booking.model.Booking;
import com.hotel_booking.model.Room;
import com.hotel_booking.model.RoomType;
import com.hotel_booking.repository.AdminRepository;
import com.hotel_booking.repository.BookingRepository;
import com.hotel_booking.repository.RoomRepository;
import com.hotel_booking.repository.RoomTypeRepository;
import com.hotel_booking.utils.Utils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdminService implements IAdminService {

    private final AdminRepository adminRepository;
    private final BookingRepository bookingRepository;
    private final RoomTypeRepository roomTypeRepository;
    private final RoomRepository roomRepository;

    // ==================== 订单管理 ====================

    @Override
    public List<AdminBookingCheckResponse> getAllBookings(String userName) {
        // 校验管理员身份（预留 JWT 拦截位置）
        Admin admin = getAdminOrThrow(userName);

        // 查出所有订单并转换
        List<Booking> bookings = bookingRepository.findAll();
        return bookings.stream()
                .map(this::convertToAdminBookingDto)
                .collect(Collectors.toList());
    }

    // ==================== 房型管理 ====================

    @Override
    public List<AdminRoomTypeCheckResponse> getAllRoomTypes(String userName) {
        Admin admin = getAdminOrThrow(userName);
        List<RoomType> roomTypes = roomTypeRepository.findAll();
        return roomTypes.stream()
                .map(this::convertToAdminRoomTypeDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addRoomType(String userName, AdminRoomTypeAddRequest dto) {
        getAdminOrThrow(userName);

        if (roomTypeRepository.findByRoomType(dto.getRoomType()).isPresent()) {
            throw new RuntimeException("RoomType already exists: " + dto.getRoomType());
        }

        RoomType roomType = new RoomType();
        roomType.setRoomType(dto.getRoomType());
        roomType.setPrice(dto.getPrice());
        roomType.setDescription(dto.getDescription());
        roomType.setTotalGuests(dto.getTotalGuests());
        roomType.setPhoto(Utils.multipartFileToBlob(dto.getPhoto()));

        roomTypeRepository.save(roomType);
        log.info("管理员 {} 新增了房型: {}", userName, roomType.getRoomType());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateRoomType(String userName, Long roomTypeId, AdminRoomTypeUpdateRequest dto) {
        getAdminOrThrow(userName);

        RoomType roomType = roomTypeRepository.findById(roomTypeId)
                .orElseThrow(() -> new RuntimeException("RoomType not found with id: " + roomTypeId));

        // 局部更新（防覆盖）
        if (dto.getPrice() != null) {
            roomType.setPrice(dto.getPrice());
        }
        if (org.springframework.util.StringUtils.hasText(dto.getDescription())) {
            roomType.setDescription(dto.getDescription());
        }
        if (dto.getTotalGuests() != null) {
            roomType.setTotalGuests(dto.getTotalGuests());
        }
        if (dto.getPhoto() != null && !dto.getPhoto().isEmpty()) {
            roomType.setPhoto(Utils.multipartFileToBlob(dto.getPhoto()));
        }

        roomTypeRepository.save(roomType);
        log.info("管理员 {} 更新了房型 ID: {}", userName, roomTypeId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void enableRoomType(String userName, Long roomTypeId) {
        getAdminOrThrow(userName);

        RoomType roomType = roomTypeRepository.findById(roomTypeId)
                .orElseThrow(() -> new RuntimeException("RoomType not found with id: " + roomTypeId));

        roomType.setIsAvailable(true);
        roomTypeRepository.save(roomType);

        log.info("管理员 {} 上架了房型 {}", userName, roomTypeId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void disableRoomType(String userName, Long roomTypeId) {
        getAdminOrThrow(userName);

        RoomType roomType = roomTypeRepository.findById(roomTypeId)
                .orElseThrow(() -> new RuntimeException("RoomType not found with id: " + roomTypeId));

        // 1. 下架房型自身
        roomType.setIsAvailable(false);
        roomTypeRepository.save(roomType);

        // 2. 级联下架该房型下的所有物理房间
        List<Room> rooms = roomType.getRooms();
        if (rooms != null && !rooms.isEmpty()) {
            for (Room room : rooms) {
                room.setIsAvailable(false);
                log.info("管理员 {} 级联下架了房间: {}", userName, room.getRoomNum());
            }
            roomRepository.saveAll(rooms); // 批量更新
        }

        log.info("管理员 {} 下架了房型: {}", userName, roomType.getRoomType());
    }

    // ==================== 物理房间管理 ====================

    @Override
    public List<AdminRoomCheckResponse> getAllRooms(String userName) {
        getAdminOrThrow(userName);
        List<Room> rooms = roomRepository.findAll();
        return rooms.stream()
                .map(this::convertToAdminRoomDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addRoom(String userName, AdminRoomAddRequest dto) {
        getAdminOrThrow(userName);

        if (roomRepository.existsByRoomNum(dto.getRoomNum())) {
            throw new RuntimeException("Room number " + dto.getRoomNum() + " already exists.");
        }

        RoomType roomType = roomTypeRepository.findByRoomType(dto.getRoomType())
                .orElseThrow(() -> new RuntimeException("RoomType not found: " + dto.getRoomType()));

        Room room = new Room();
        room.setRoomNum(dto.getRoomNum());
        room.setRoomType(roomType);

        roomRepository.save(room);
        log.info("管理员 {} 新增了房间: {}, 所属房型: {}", userName, room.getRoomNum(), roomType.getRoomType());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateRoom(String userName, Long roomId, AdminRoomUpdateRequest dto) {
        getAdminOrThrow(userName);

        Room room = roomRepository.findById(roomId)
                .orElseThrow(() -> new RuntimeException("Room not found with id: " + roomId));

        // 局部更新
        if (dto.getRoomNum() != null && !dto.getRoomNum().trim().isEmpty()) {
            if (!room.getRoomNum().equals(dto.getRoomNum())
                    && roomRepository.existsByRoomNum(dto.getRoomNum())) {
                throw new RuntimeException("Room number " + dto.getRoomNum() + " already exists.");
            }
            room.setRoomNum(dto.getRoomNum());
        }

        if (dto.getRoomType() != null) {
            RoomType newRoomType = roomTypeRepository.findByRoomType(dto.getRoomType())
                    .orElseThrow(() -> new RuntimeException("RoomType not found: " + dto.getRoomType()));

            if (!room.getRoomType().getId().equals(newRoomType.getId())) {
                room.setRoomType(newRoomType);
            }
        }

        roomRepository.save(room);
        log.info("管理员 {} 更新了房间 ID: {}", userName, roomId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void enableRoom(String userName, Long roomId) {
        getAdminOrThrow(userName);

        Room room = roomRepository.findById(roomId)
                .orElseThrow(() -> new RuntimeException("Room not found with id: " + roomId));

        // 联动上架对应的房型
        RoomType roomType = room.getRoomType();
        if (roomType != null && !roomType.getIsAvailable()) {
            roomType.setIsAvailable(true);
        }

        room.setIsAvailable(true);
        roomRepository.save(room);

        log.info("管理员 {} 上架了房间 {}，并确保其所属房型已上架", userName, room.getRoomNum());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void disableRoom(String userName, Long roomId) {
        getAdminOrThrow(userName);

        Room room = roomRepository.findById(roomId)
                .orElseThrow(() -> new RuntimeException("Room not found with id: " + roomId));

        room.setIsAvailable(false);
        roomRepository.save(room);

        log.info("管理员 {} 下架了房间: {}", userName, room.getRoomNum());
    }

    // ==================== 私有辅助方法 ====================

    private Admin getAdminOrThrow(String userName) {
        return adminRepository.findByUserName(userName)
                .orElseThrow(() -> new RuntimeException("admin " + userName + " does not exist or login expired"));
    }

    private AdminBookingCheckResponse convertToAdminBookingDto(Booking booking) {
        AdminBookingCheckResponse dto = new AdminBookingCheckResponse();
        dto.setBookingId(booking.getBookingId());
        dto.setUserName(booking.getUser().getUserName());
        dto.setUserLastName(booking.getUser().getLastName());
        dto.setUserEmail(booking.getUser().getEmail());
        dto.setRoomDto(convertToAdminRoomDto(booking.getRoom()));
        dto.setCheckInDate(booking.getCheckInDate());
        dto.setCheckOutDate(booking.getCheckOutDate());
        dto.setTotalPrice(booking.getTotalPrice());
        dto.setStatus(booking.getStatus());
        dto.setRoomTypeSnapshot(booking.getRoomTypeSnapshot());
        dto.setRoomPriceSnapshot(booking.getRoomPriceSnapshot());
        return dto;
    }

    private AdminRoomCheckResponse convertToAdminRoomDto(Room room) {
        AdminRoomCheckResponse dto = new AdminRoomCheckResponse();
        dto.setId(room.getId());
        dto.setRoomNum(room.getRoomNum());
        dto.setIsAvailable(room.getIsAvailable());
        dto.setRoomTypeDto(convertToAdminRoomTypeDto(room.getRoomType()));
        return dto;
    }

    private AdminRoomTypeCheckResponse convertToAdminRoomTypeDto(RoomType roomType) {
        AdminRoomTypeCheckResponse dto = new AdminRoomTypeCheckResponse();
        dto.setId(roomType.getId());
        dto.setRoomType(roomType.getRoomType());
        dto.setPrice(roomType.getPrice());
        dto.setDescription(roomType.getDescription());
        dto.setTotalGuests(roomType.getTotalGuests());
        dto.setIsAvailable(roomType.getIsAvailable());

        String base64Photo = Utils.blobToBase64(roomType.getPhoto());
        dto.setPhoto(base64Photo);

        if (roomType.getPhoto() != null && base64Photo == null) {
            log.warn("房型 ID: {} 的图片解析失败，已降级处理", roomType.getId());
        }
        return dto;
    }
}
