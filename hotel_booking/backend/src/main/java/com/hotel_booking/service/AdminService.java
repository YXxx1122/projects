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
                .orElseThrow(() -> new RuntimeException("Room not found with id: " + roomId));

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
                .orElseThrow(() -> new RuntimeException("RoomType not found with id: " + roomTypeId));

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
        // 0. 校验管理员
        getAdminOrThrow(userName);

        // 1. 验证房型是否存在
        RoomType roomType = roomTypeRepository.findById(roomTypeId)
                .orElseThrow(() -> new RuntimeException("RoomType not found with id: " + roomTypeId));

        // 2. 局部更新：只有传了有效值（不为 null 且不为空字符串）才进行覆盖
        if (dto.getPrice() != null) {
            roomType.setPrice(dto.getPrice());
        }

        // ✅ 修复 1：增加 StringUtils.hasText() 判断，防止前端传空字符串 ""
        if (org.springframework.util.StringUtils.hasText(dto.getDescription())) {
            roomType.setDescription(dto.getDescription());
        }

        if (dto.getTotalGuests() != null) {
            roomType.setTotalGuests(dto.getTotalGuests());
        }

        // ✅ 修复 2：必须判断文件是否为空，只有真的上传了新图片才替换！
        if (dto.getPhoto() != null && !dto.getPhoto().isEmpty()) {
            roomType.setPhoto(Utils.multipartFileToBlob(dto.getPhoto()));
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
                .orElseThrow(() -> new RuntimeException("Room not found with id: " + roomId));

        // 2. 局部更新：只有传了值（不为 null）才进行覆盖
        if (dto.getRoomNum() != null && !dto.getRoomNum().trim().isEmpty()) {
            // ⚠️ 防重校验：如果修改了房间号，且新房间号已被别人占用，则拒绝
            if (!room.getRoomNum().equals(dto.getRoomNum())
                    && roomRepository.existsByRoomNum(dto.getRoomNum())) {
                throw new RuntimeException("Room number " + dto.getRoomNum() + " already exists.");
            }
            room.setRoomNum(dto.getRoomNum());
        }

        if (dto.getRoomType() != null) {
            // ✅ 查出实体并解包，如果找不到直接抛异常
            RoomType newRoomType = roomTypeRepository.findByRoomType(dto.getRoomType())
                    .orElseThrow(() -> new RuntimeException("RoomType not found: " + dto.getRoomType()));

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
            throw new RuntimeException("RoomType already exists: " + dto.getRoomType());
        }

        // 2. 构建新实体
        RoomType roomType = new RoomType();
        roomType.setRoomType(dto.getRoomType());
        roomType.setPrice(dto.getPrice());
        roomType.setDescription(dto.getDescription());
        roomType.setTotalGuests(dto.getTotalGuests());

        // 3. 图片处理（Base64 转 Blob）
        roomType.setPhoto(Utils.multipartFileToBlob(dto.getPhoto()));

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
            throw new RuntimeException("Room number " + dto.getRoomNum() + " already exists.");
        }

        // 2. 校验关联的房型是否存在
        RoomType roomType = roomTypeRepository.findByRoomType(dto.getRoomType())
                .orElseThrow(() -> new RuntimeException("RoomType not found: " + dto.getRoomType()));

        // 3. 构建并保存新房间
        Room room = new Room();
        room.setRoomNum(dto.getRoomNum());
        room.setRoomType(roomType);

        roomRepository.save(room);

        log.info("管理员 {} 新增了房间: {}, 所属房型: {}", userName, room.getRoomNum(), roomType.getRoomType());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void enableRoom(String userName, Long roomId) {

        Admin admin = getAdminOrThrow(userName);

        // 1. 查询房间是否存在
        Room room = roomRepository.findById(roomId)
                .orElseThrow(() -> new RuntimeException("Room not found with id: " + roomId));

        // 2. ⭐ 新增逻辑：联动上架对应的房型
        RoomType roomType = room.getRoomType();
        if (roomType != null && !roomType.getIsAvailable()) {
            roomType.setIsAvailable(true);
            // 因为 Room 和 RoomType 是多对一关联，如果 RoomType 是持久化状态，
            // 理论上不用显式调用 roomTypeRepository.save(roomType)，保存 room 也会级联更新。
            // 但为了严谨起见，显式调用一下也没坏处（或者直接用 roomTypeRepository.save）。
        }

        // 3. 上架房间自身
        room.setIsAvailable(true);

        // 保存房间（如果级联配置了，房型状态也会跟着更新；如果没有，手动存一下房型最稳妥）
        roomRepository.save(room);

        // 如果你不放心，可以把下面的注释放开，双重保险
        // roomTypeRepository.save(roomType);

        log.info("管理员 {} 上架了房间 {}，并确保其所属房型已上架", userName, room.getRoomNum());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void enableRoomType(String userName, Long roomTypeId) {

        Admin admin = getAdminOrThrow(userName);

        // 查询房型是否存在
        RoomType roomType = roomTypeRepository.findById(roomTypeId)
                .orElseThrow(() -> new RuntimeException("RoomType not found with id: " + roomTypeId));

        // 1. 下架房型自身
        roomType.setIsAvailable(true);
        roomTypeRepository.save(roomType);

        log.info("管理员 {} 上架了房型 {}", userName, roomTypeId);
    }

    private Admin getAdminOrThrow(String userName) {
        return adminRepository.findByUserName(userName)
                .orElseThrow(() -> new RuntimeException("admin" + userName + "does not exist or login expired"));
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
