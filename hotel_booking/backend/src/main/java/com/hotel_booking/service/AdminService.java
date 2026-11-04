package com.hotel_booking.service;

import com.hotel_booking.dto.admin.*;
import com.hotel_booking.exception.*;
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

@Slf4j // 自动生成 log 对象
@Service
@RequiredArgsConstructor
public class AdminService implements IAdminService {

    private final AdminRepository adminRepository;
    private final BookingRepository bookingRepository;
    private final RoomTypeRepository roomTypeRepository;
    private final RoomRepository roomRepository;

    @Override
    public List<AdminBookingDto> getAllBookings(String userName) {
        // 1. 先根据 userName 查出对应的 Admin 实体
        // ⚠️ 注意：这里用 orElseThrow，如果前端传的 Token 里的用户名在数据库找不到，直接抛异常
        Admin admin = getAdminOrThrow(userName);

        // 2. 根据查出来的 user 的 id，去 Booking 表查订单
        List<Booking> bookings = bookingRepository.findAll();

        // 3. 把查出来的 Booking 实体列表，转成 BookingDto 列表返回给前端
        return bookings.stream()
                .map(this::convertToAdminBookingDto)
                .collect(Collectors.toList());
    }

    @Override
    public List<AdminRoomTypeDto> getAllRoomTypes(String userName) {
        Admin admin = getAdminOrThrow(userName);
        List<RoomType> roomTypes = roomTypeRepository.findAll();
        return roomTypes.stream()
                .map(this::convertToAdminRoomTypeDto)
                .collect(Collectors.toList());
    }

    @Override
    public List<AdminRoomDto> getAllRooms(String userName) {
        Admin admin = getAdminOrThrow(userName);
        List<Room> rooms = roomRepository.findAll();
        return rooms.stream()
                .map(this::convertToAdminRoomDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void disableRoom(String userName, Long roomId) {
        Admin admin = getAdminOrThrow(userName);

        // 查询房间是否存在
        Room room = roomRepository.findById(roomId)
                .orElseThrow(() -> new RoomNotFoundException("Room not found with id: " + roomId));

        // 执行软删除
        room.setIsAvailable(false);
        roomRepository.save(room);

        log.info("管理员 {} 下架了房间: {}", userName, room.getRoomNum());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void disableRoomType(String userName, Long roomTypeId) {
        Admin admin = getAdminOrThrow(userName);

        // 查询房型是否存在
        RoomType roomType = roomTypeRepository.findById(roomTypeId)
                .orElseThrow(() -> new RoomTypeNotFoundException("RoomType not found with id: " + roomTypeId));

        // 1. 下架房型自身
        roomType.setIsAvailable(false);
        roomTypeRepository.save(roomType);

        // 2. ⭐ 级联：下架该房型下的所有物理房间
        List<Room> rooms = roomType.getRooms();
        if (rooms != null && !rooms.isEmpty()) {
            for (Room room : rooms) {
                room.setIsAvailable(false);
                log.info("管理员 {} 下架了房间: {}", userName, room.getRoomNum());
            }
            roomRepository.saveAll(rooms); // 批量更新
        }

        log.info("管理员 {} 下架了房型: {}", userName, roomType.getRoomType());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateRoomType(String userName, Long roomTypeId, AdminRoomTypeUpdateDto dto) {
        Admin admin = getAdminOrThrow(userName);

        // 1. 验证房型是否存在
        RoomType roomType = roomTypeRepository.findById(roomTypeId)
                .orElseThrow(() -> new RoomTypeNotFoundException("RoomType not found with id: " + roomTypeId));

        // 2. 局部更新：只有传了值（不为 null）才进行覆盖
        if (dto.getPrice() != null) {
            roomType.setPrice(dto.getPrice());
        }
        if (dto.getDescription() != null) {
            roomType.setDescription(dto.getDescription());
        }
        if (dto.getTotalGuests() != null) {
            roomType.setTotalGuests(dto.getTotalGuests());
        }
        if (dto.getPhoto() != null && !dto.getPhoto().trim().isEmpty()) {
            // 前端传的是 Base64 字符串，需要调用工具类转为 Blob
            try {
                roomType.setPhoto(Utils.base64ToBlob(dto.getPhoto()));
            } catch (Exception e) {
                log.error("图片 Base64 转换失败", e);
                throw new PhotoFormatTransferException("Invalid photo format.");
            }
        }

        // 3. 保存更新
        roomTypeRepository.save(roomType);

        log.info("管理员 {} 更新了房型 ID: {}", userName, roomTypeId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateRoom(String userName, Long roomId, AdminRoomUpdateDto dto) {
        Admin admin = getAdminOrThrow(userName);

        // 1. 验证房间是否存在
        Room room = roomRepository.findById(roomId)
                .orElseThrow(() -> new RoomNotFoundException("Room not found with id: " + roomId));

        // 2. 局部更新：只有传了值（不为 null）才进行覆盖
        if (dto.getRoomNum() != null && !dto.getRoomNum().trim().isEmpty()) {
            // ⚠️ 防重校验：如果修改了房间号，且新房间号已被别人占用，则拒绝
            if (!room.getRoomNum().equals(dto.getRoomNum())
                    && roomRepository.existsByRoomNum(dto.getRoomNum())) {
                throw new AlreadyExistException("Room number " + dto.getRoomNum() + " already exists.");
            }
            room.setRoomNum(dto.getRoomNum());
        }

        if (dto.getRoomType() != null) {
            // ✅ 查出实体并解包，如果找不到直接抛异常
            RoomType newRoomType = roomTypeRepository.findByRoomType(dto.getRoomType())
                    .orElseThrow(() -> new RoomTypeNotFoundException("RoomType not found: " + dto.getRoomType()));

            // 只有房型确实发生变化时才赋值（减少不必要的更新）
            if (!room.getRoomType().getId().equals(newRoomType.getId())) {
                room.setRoomType(newRoomType);
            }
        }

        // 3. 保存更新
        roomRepository.save(room);

        log.info("管理员 {} 更新了房间 ID: {}", userName, roomId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addRoomType(String userName, AdminRoomTypeAddDto dto) {
        Admin admin = getAdminOrThrow(userName);

        // 1. 校验房型名称是否已存在（防重）
        if (roomTypeRepository.findByRoomType(dto.getRoomType()).isPresent()) {
            throw new AlreadyExistException("RoomType already exists: " + dto.getRoomType());
        }

        // 2. 构建新实体
        RoomType roomType = new RoomType();
        roomType.setRoomType(dto.getRoomType());
        roomType.setPrice(dto.getPrice());
        roomType.setDescription(dto.getDescription());
        roomType.setTotalGuests(dto.getTotalGuests());

        // 3. 图片处理（Base64 转 Blob）
        if (dto.getPhoto() != null && !dto.getPhoto().trim().isEmpty()) {
            try {
                roomType.setPhoto(Utils.base64ToBlob(dto.getPhoto()));
            } catch (Exception e) {
                log.error("图片转换失败", e);
                throw new PhotoFormatTransferException("Invalid photo format.");
            }
        }

        // 4. 保存
        roomTypeRepository.save(roomType);

        log.info("管理员 {} 新增了房型: {}", userName, roomType.getRoomType());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addRoom(String userName, AdminRoomAddDto dto) {
        Admin admin = getAdminOrThrow(userName);

        // 1. 校验房间号是否已经存在（防重）
        if (roomRepository.existsByRoomNum(dto.getRoomNum())) {
            throw new AlreadyExistException("Room number " + dto.getRoomNum() + " already exists.");
        }

        // 2. 校验关联的房型是否存在
        RoomType roomType = roomTypeRepository.findByRoomType(dto.getRoomType())
                .orElseThrow(() -> new RoomTypeNotFoundException("RoomType not found: " + dto.getRoomType()));

        // 3. 构建并保存新房间
        Room room = new Room();
        room.setRoomNum(dto.getRoomNum());
        room.setRoomType(roomType);

        roomRepository.save(room);

        log.info("管理员 {} 新增了房间: {}, 所属房型: {}", userName, room.getRoomNum(), roomType.getRoomType());
    }

    private Admin getAdminOrThrow(String userName) {
        return adminRepository.findByUserName(userName)
                .orElseThrow(() -> new UserNotFoundException("admin does not exist or login expired"));
    }

    private AdminBookingDto convertToAdminBookingDto(Booking booking) {

        AdminBookingDto adminBookingDto = new AdminBookingDto();
        adminBookingDto.setBookingId(booking.getBookingId());

        // User
        adminBookingDto.setUserName(booking.getUser().getUserName());
        adminBookingDto.setUserLastName(booking.getUser().getLastName());
        adminBookingDto.setUserEmail(booking.getUser().getEmail());

        adminBookingDto.setRoomDto(convertToAdminRoomDto(booking.getRoom()));

        adminBookingDto.setCheckInDate(booking.getCheckInDate());
        adminBookingDto.setCheckOutDate(booking.getCheckOutDate());
        adminBookingDto.setTotalPrice(booking.getTotalPrice());
        adminBookingDto.setStatus(booking.getStatus());
        adminBookingDto.setRoomTypeSnapshot(booking.getRoomTypeSnapshot());
        adminBookingDto.setRoomPriceSnapshot(booking.getRoomPriceSnapshot());

        return adminBookingDto;
    }

    private AdminRoomDto convertToAdminRoomDto(Room room) {
        AdminRoomDto roomDto = new AdminRoomDto();
        roomDto.setId(room.getId());
        roomDto.setRoomNum(room.getRoomNum());
        roomDto.setIsAvailable(room.getIsAvailable());
        roomDto.setRoomTypeDto(convertToAdminRoomTypeDto(room.getRoomType()));
        return roomDto;
    }

    private AdminRoomTypeDto convertToAdminRoomTypeDto(RoomType roomType) {
        AdminRoomTypeDto roomTypeDto = new AdminRoomTypeDto();
        roomTypeDto.setId(roomType.getId());
        roomTypeDto.setRoomType(roomType.getRoomType());
        roomTypeDto.setPrice(roomType.getPrice());
        roomTypeDto.setDescription(roomType.getDescription());
        roomTypeDto.setTotalGuests(roomType.getTotalGuests());
        roomTypeDto.setIsAvailable(roomType.getIsAvailable());

        String base64Photo = Utils.blobToBase64(roomType.getPhoto());
        roomTypeDto.setPhoto(base64Photo);
        // 记录是哪个房型图片坏了，可以在工具类返回 null 时在这里补一句日志
        if (roomType.getPhoto() != null && base64Photo == null) {
            log.warn("房型 ID: {} 的图片解析失败，已降级处理", roomType.getId());
        }

        return roomTypeDto;
    }
}
