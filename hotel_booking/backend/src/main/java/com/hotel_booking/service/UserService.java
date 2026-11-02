package com.hotel_booking.service;

import com.hotel_booking.dto.user.UserBookingDto;
import com.hotel_booking.dto.user.UserBookingRequestDto;
import com.hotel_booking.exception.*;
import com.hotel_booking.model.*;
import com.hotel_booking.repository.BookingRepository;
import com.hotel_booking.repository.RoomTypeRepository;
import com.hotel_booking.repository.UserRepository;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j // 自动生成 log 对象
@Service
@RequiredArgsConstructor
public class UserService implements IUserService{

    private final UserRepository userRepository;
    private final BookingRepository bookingRepository;
    private final RoomTypeRepository roomTypeRepository;

    @Override
    public List<UserBookingDto> getMyBookings(String userName) {

        // 1. 先根据 userName 查出对应的 User 实体
        // ⚠️ 注意：这里用 orElseThrow，如果前端传的 Token 里的用户名在数据库找不到，直接抛异常
        User user = userRepository.findByUserName(userName)
                .orElseThrow(() -> new UserNotFoundException("user does not exist or login expired"));

        // 2. 根据查出来的 user 的 id，去 Booking 表查订单
        List<Booking> bookings = bookingRepository.findByUserId(user.getId());

        // 3. 把查出来的 Booking 实体列表，转成 BookingDto 列表返回给前端
        return bookings.stream()
                .map(this::convertToUserBookingDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class) // 必须加事务，保证要么全成功，要么全失败
    public void bookRoom(String userName, UserBookingRequestDto requestDto) {

        // 1. 根据 userName 查找 User 实体
        User user = userRepository.findByUserName(userName)
                .orElseThrow(() -> new UserNotFoundException("user not found"));

        // 2. 验证日期合法性 (入住必须早于退房，且不能订过去的日期)
        validateBookingDates(requestDto.getCheckInDate(), requestDto.getCheckOutDate());

        // 3. 查找该房型实体
        RoomType roomType = roomTypeRepository.findByRoomType(requestDto.getRoomType())
                .orElseThrow(() -> new RoomNotFoundException("roomType not exists"));

        // 4. 校验房型本身是否上架
        if (!roomType.getIsAvailable()) {
            throw new RoomNotFoundException("roomType not available");
        }

        // 5. ⭐ 调用抽离出来的排房算法，直接拿到分给你的房间！
        Room assignedRoom = assignAvailableRoom(roomType, requestDto.getCheckInDate(), requestDto.getCheckOutDate());

        // 6. 计算价格并生成订单快照
        long days = ChronoUnit.DAYS.between(requestDto.getCheckInDate(), requestDto.getCheckOutDate());
        BigDecimal totalPrice = roomType.getPrice().multiply(new BigDecimal(days));

        Booking booking = new Booking();
        booking.setUser(user);
        booking.setRoom(assignedRoom);
        booking.setCheckInDate(requestDto.getCheckInDate());
        booking.setCheckOutDate(requestDto.getCheckOutDate());
        booking.setTotalPrice(totalPrice);
        booking.setStatus(BookingStatus.PENDING);
        booking.setRoomTypeSnapshot(roomType.getRoomType());
        booking.setRoomPriceSnapshot(roomType.getPrice());

        // 7. 保存订单
        bookingRepository.save(booking);
    }

    @Override
    @Transactional(rollbackFor = Exception.class) // 必须加事务
    public void cancelBooking(String currentUserName, Long bookingId) {

        // 1. 验证用户是否存在（虽然 JWT 能保证，但查一下最稳妥）
        User user = userRepository.findByUserName(currentUserName)
                .orElseThrow(() -> new UserNotFoundException("user not found"));

        // 2. 验证订单是否存在
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new BookingNotFoundException("booking not found"));

        // 3. ⭐ 验证是否为该用户的订单（防水平越权）
        // 比较订单关联的用户ID 和 当前查出的用户ID
        if (!booking.getUser().getId().equals(user.getId())) {
            throw new UnauthorizedAccessException("you don't have permission to cancel this booking.");
        }

        // 4. 验证订单状态（可选，但非常专业）
        // 已经取消、已入住、已完成的订单，绝不能再取消
        if (booking.getStatus() == BookingStatus.CANCELLED ||
                booking.getStatus() == BookingStatus.CHECKED_IN ||
                booking.getStatus() == BookingStatus.COMPLETED) {
            throw new InvalidBookingStatusException("this booking cannot be cancelled.");
        }

        // 5. 执行软删除（修改状态为已取消）
        booking.setStatus(BookingStatus.CANCELLED);
        bookingRepository.save(booking);
    }

    private UserBookingDto convertToUserBookingDto(Booking booking) {

        UserBookingDto userBookingDto = new UserBookingDto();
        userBookingDto.setBookingId(booking.getBookingId());
        userBookingDto.setCheckInDate(booking.getCheckInDate());
        userBookingDto.setCheckOutDate(booking.getCheckOutDate());
        userBookingDto.setTotalPrice(booking.getTotalPrice());
        userBookingDto.setStatus(booking.getStatus());
        userBookingDto.setRoomTypeSnapshot(booking.getRoomTypeSnapshot());
        userBookingDto.setRoomPriceSnapshot(booking.getRoomPriceSnapshot());

        return userBookingDto;
    }

    private void validateBookingDates(LocalDate checkInDate, LocalDate checkOutDate) {
        // 校验入住日期不能是过去
        if (checkInDate.isBefore(LocalDate.now())) {
            throw new DateInvalidException("Cannot book a room for a past date.");
        }
        // 校验退房日期必须晚于入住日期
        if (!checkInDate.isBefore(checkOutDate)) {
            throw new DateInvalidException("Check-out date must be after check-in date.");
        }
    }

    /**
     * 核心排房算法：查找并分配一间在指定时间段内空闲的物理房间
     *
     * @param roomType 房型实体（包含其下的所有房间）
     * @param checkIn  入住日期
     * @param checkOut 退房日期
     * @return 分配到的空闲房间
     */
    private Room assignAvailableRoom(RoomType roomType, LocalDate checkIn, LocalDate checkOut) {
        /*
            ⭐ 核心
            “数量计算法”（库存扣减逻辑）：
            一个房型有 10 个房间，只要这个时间段内，未取消的订单数量小于 10，就肯定有空房！
        */

        // 1. 过滤出所有“物理状态上架”的房间,从 RoomType 的 List<Room> 中，利用 Stream 流过滤出“上架可用”的物理房间
        // 注意：这里会触发懒加载查询（去数据库查一次 room 表）
        List<Room> availableRooms = roomType.getRooms().stream()
                .filter(Room::getIsAvailable)
                .toList();
        if (availableRooms.isEmpty()) {
            throw new RoomNotFoundException("Room type is not available (no active physical rooms).");
        }

        // 2. 一次性查出该时间段内所有被占用的房间 ID
        List<Long> occupiedRoomIds = bookingRepository.findOccupiedRoomIds(checkIn, checkOut);

        // 3. 从可用房间中，剔除被占用的，挑出第一间
        return availableRooms.stream()
                .filter(room -> !occupiedRoomIds.contains(room.getId()))
                .findFirst()
                .orElseThrow(() -> new RoomNotFoundException("Sorry, all rooms of this type are occupied for the selected dates."));
    }
}
