package com.hotel_booking.service;

import com.hotel_booking.dto.user.UserBookingCheckResponse;
import com.hotel_booking.dto.user.UserBookRoomRequest;
import com.hotel_booking.dto.user.UserRegisterRequest;
import com.hotel_booking.model.*;
import com.hotel_booking.repository.BookingRepository;
import com.hotel_booking.repository.RoomRepository;
import com.hotel_booking.repository.RoomTypeRepository;
import com.hotel_booking.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserService implements IUserService {

    private final UserRepository userRepository;
    private final BookingRepository bookingRepository;
    private final RoomTypeRepository roomTypeRepository;
    private final RoomRepository roomRepository;

    private final PasswordEncoder passwordEncoder;

    // ==================== 接口实现 ====================

    @Override
    public List<UserBookingCheckResponse> getMyBookings(Long userId) {

        // 1. 根据查出来的 user 的 id，去 Booking 表查订单
        List<Booking> bookings = bookingRepository.findByUserId(userId);

        // 2. 把查出来的 Booking 实体列表，转成 DTO 列表返回
        return bookings.stream()
                .map(this::convertToUserBookingDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void bookRoom(Long userId, UserBookRoomRequest requestDto) {
        // 1. 查找用户，使用 JPA 代理引用，防止每次都要查出 User 的完整字段
        User userProxy = userRepository.getReferenceById(userId);

        // 2. 验证日期合法性
        validateBookingDates(requestDto.getCheckInDate(), requestDto.getCheckOutDate());

        // 3. 查找并校验房型
        RoomType roomType = roomTypeRepository.findByRoomType(requestDto.getRoomType())
                .orElseThrow(() -> new RuntimeException("Room type not exists."));
        if (!roomType.getIsAvailable()) {
            throw new RuntimeException("Room type is not available.");
        }

        // 4. ⭐ 逐个尝试抢房：抢到就停，被抢走就试下一间
        Long claimedRoomId = claimAvailableRoom(
                roomType, requestDto.getCheckInDate(), requestDto.getCheckOutDate()
        );

//        // 4. ⭐ 核心排房算法：分配可用房间
//        Room assignedRoom = assignAvailableRoom(roomType, requestDto.getCheckInDate(), requestDto.getCheckOutDate());
//
//        // ⭐ 核心修改：强行触发一次乐观锁更新！
//        // 为了更新而更新（JPA 发现版本号变了，就会触发 UPDATE ... WHERE version = ?）
//        try {
//            // 只要 save 被调用，JPA 就会在事务提交时校验 version 字段
//            roomRepository.save(assignedRoom);
//        } catch (ObjectOptimisticLockingFailureException e) {
//            // 如果抛出这个异常，说明在你查出来和保存的这几毫秒里，有另一个线程把这间房抢走并修改了 version
//            throw new RuntimeException("This room is booked right now, please try again.");
//        }

        // 5. 计算价格并生成订单快照
        long days = ChronoUnit.DAYS.between(requestDto.getCheckInDate(), requestDto.getCheckOutDate());
        BigDecimal totalPrice = roomType.getPrice().multiply(new BigDecimal(days));

        Booking booking = new Booking();
        booking.setUser(userProxy);
//        booking.setRoom(assignedRoom);
        booking.setRoom(roomRepository.getReferenceById(claimedRoomId));
        booking.setCheckInDate(requestDto.getCheckInDate());
        booking.setCheckOutDate(requestDto.getCheckOutDate());
        booking.setTotalPrice(totalPrice);
        booking.setStatus(BookingStatus.PENDING);

        // 冻结快照
        booking.setRoomTypeSnapshot(roomType.getRoomType());
        booking.setRoomPriceSnapshot(roomType.getPrice());

        // 6. 保存订单
        bookingRepository.save(booking);

//        log.info("用户 id {} 预定了房型 {} 房间 {}", userId, roomType.getId(), assignedRoom.getId());
        log.info("用户 id {} 预定了房型 {} 房间 {}", userId, roomType.getId(), claimedRoomId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelBooking(Long userId, Long bookingId) {

        // 1. 验证订单是否存在
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new RuntimeException("Booking not found."));

        // 2. ⭐ 防水平越权校验
        if (!booking.getUser().getId().equals(userId)) {
            throw new RuntimeException("You don't have permission to cancel this booking.");
        }

        // 3. 状态机校验（已取消、已入住、已完成的订单不能取消）
        if (booking.getStatus() == BookingStatus.CANCELLED ||
                booking.getStatus() == BookingStatus.CHECKED_IN ||
                booking.getStatus() == BookingStatus.COMPLETED) {
            throw new RuntimeException("This booking cannot be cancelled.");
        }

        // 4. 执行软删除（修改状态）
        booking.setStatus(BookingStatus.CANCELLED);
        bookingRepository.save(booking);

        log.info("用户 id {} 取消了订单 bookingId {}", userId, bookingId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void register(UserRegisterRequest request) {
        // 1. 校验用户名是否已存在
        if (userRepository.findByUserName(request.getUserName()).isPresent()) {
            throw new RuntimeException("用户名已被注册");
        }

        // 2. 校验邮箱是否已存在
        if (userRepository.findByEmail(request.getEmail()).isPresent()) {
            throw new RuntimeException("邮箱已被注册");
        }

        // 3. 构建 User 实体
        User user = new User();
        user.setUserName(request.getUserName());
        user.setEmail(request.getEmail());
        // 密码必须加密存储！绝不能直接存明文
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setFirstName(request.getFirstName());
        user.setLastName(request.getLastName());

        // 4. 保存到数据库
        userRepository.save(user);

        log.info("新用户注册成功: {}", user.getUserName());
    }

    // ==================== 私有辅助方法 ====================

    /**
     * 核心排房算法：按顺序逐个尝试"原子抢占"，抢到第一间就返回。
     * 返回值为房间 id，而不是实体 —— 因为抢房后实体里的 version 已经是旧值。
     */
    private Long claimAvailableRoom(RoomType roomType, LocalDate checkIn, LocalDate checkOut) {

        // 1. 过滤出物理上架的房间（必须 collect，toList() 是不可变列表，shuffle 会抛异常）
        List<Room> availableRooms = roomType.getRooms().stream()
                .filter(Room::getIsAvailable)
                .collect(Collectors.toList());
        if (availableRooms.isEmpty()) {
            throw new RuntimeException("Room type is not available (no active physical rooms).");
        }

        // 2. 一次查出该时段已被占用的房间 id（防 N+1）
        List<Long> occupiedRoomIds = bookingRepository.findOccupiedRoomIds(checkIn, checkOut);

        // 3. 得到候选房间列表
        List<Room> candidates = availableRooms.stream()
                .filter(room -> !occupiedRoomIds.contains(room.getId()))
                .collect(Collectors.toList());
        if (candidates.isEmpty()) {
            throw new RuntimeException("Sorry, all rooms of this type are occupied for the selected dates.");
        }

        // 4. ⭐ 打散顺序：否则所有并发请求都会去抢 id 最小的那一间，失败率会非常高
        Collections.shuffle(candidates);

        // 5. 逐个 CAS 抢占
        for (Room candidate : candidates) {
            Integer expectedVersion = candidate.getVersion() == null ? 0 : candidate.getVersion();

            int rows = roomRepository.claimRoom(candidate.getId(), expectedVersion);

            if (rows == 1) {
                log.info("房间 {} 抢占成功（原 version={}）", candidate.getId(), expectedVersion);
                return candidate.getId();               // 抢到了，立刻停
            }
            log.debug("房间 {} 已被并发请求抢走，尝试下一间", candidate.getId());
        }

        // 6. 候选全部被抢空，说明真的没房了
        throw new RuntimeException(
                "The last room of this type was just taken by another user. Please refresh and try again.");
    }

    /**
     * 核心排房算法：查找并分配一间在指定时间段内空闲的物理房间
     */
//    private Room assignAvailableRoom(RoomType roomType, LocalDate checkIn, LocalDate checkOut) {
//        // 1. 过滤出所有“物理状态上架”的房间（懒加载）
//        List<Room> availableRooms = roomType.getRooms().stream()
//                .filter(Room::getIsAvailable)
//                .toList();
//        if (availableRooms.isEmpty()) {
//            throw new RuntimeException("Room type is not available (no active physical rooms).");
//        }
//
//        // 2. 一次性查出该时间段内所有被占用的房间 ID（防 N+1）
//        List<Long> occupiedRoomIds = bookingRepository.findOccupiedRoomIds(checkIn, checkOut);
//
//        // 3. 从可用房间中，剔除被占用的，挑出第一间
//        return availableRooms.stream()
//                .filter(room -> !occupiedRoomIds.contains(room.getId()))
//                .findFirst()
//                .orElseThrow(() -> new RuntimeException("Sorry, all rooms of this type are occupied for the selected dates."));
//    }

    private void validateBookingDates(LocalDate checkInDate, LocalDate checkOutDate) {
        if (checkInDate.isBefore(LocalDate.now())) {
            throw new RuntimeException("Cannot book a room for a past date.");
        }
        if (!checkInDate.isBefore(checkOutDate)) {
            throw new RuntimeException("Check-out date must be after check-in date.");
        }
    }

    private UserBookingCheckResponse convertToUserBookingDto(Booking booking) {
        UserBookingCheckResponse dto = new UserBookingCheckResponse();
        dto.setId(booking.getBookingId()); // 加上 ID 方便前端取消订单
        dto.setCheckInDate(booking.getCheckInDate());
        dto.setCheckOutDate(booking.getCheckOutDate());
        dto.setTotalPrice(booking.getTotalPrice());
        dto.setStatus(booking.getStatus());
        dto.setRoomTypeSnapshot(booking.getRoomTypeSnapshot());
        dto.setRoomPriceSnapshot(booking.getRoomPriceSnapshot());

        return dto;
    }
}
