package com.hotel_booking.service;

import com.hotel_booking.dto.user.UserBookRoomRequest;
import com.hotel_booking.dto.user.UserBookingCheckResponse;
import com.hotel_booking.repository.RoomTypeRepository;
import com.hotel_booking.security.user.HotelUserDetails;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class HotelTools {

    private final RagService ragService;
    private final RoomTypeRepository roomTypeRepository;
    private final UserService userService;

    // 提取一个私有方法，专门用来安全获取当前登录用户的 ID
    private Long getCurrentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof HotelUserDetails)) {
            throw new IllegalStateException("用户未登录或身份认证已过期，请重新登录。");
        }
        return ((HotelUserDetails) authentication.getPrincipal()).getId();
    }

    @Tool(description = "Retrieves information from the local hotel knowledge base when the user asks about business-related topics such as hotel policies, checkout rules, or facility services.")
    public String searchHotelKnowledge(
            @ToolParam(description = "The specific question the user wants to retrieve, e.g., check-out time, pet policy.") String query) {
        log.info("🤖 [Agent 动作] 触发了 RAG 检索工具，查询词: {}", query);

        String context = ragService.getContextForAgent(query);

        // 👇 新增：打印返回结果
        String logSnippet = context.length() > 100 ? context.substring(0, 100) + "...[截断]" : context;
        log.info("👀 [Agent 观察] 检索工具返回的上下文:\n{}", logSnippet);

        return context;
    }

    @Tool(description = "Queries the hotel's currently available room types, along with their corresponding prices, occupancy limits, and other details.")
    public String getAvailableRoomTypes() {
        log.info("🤖 Agent 触发了房型查询工具");
        return roomTypeRepository.findByIsAvailableTrue().stream()
                .map(rt -> String.format("Room Type: %s, Price: %s, Max Occupancy: %d, Description: %s",
                        rt.getRoomType(), rt.getPrice(), rt.getTotalGuests(), rt.getDescription()))
                .collect(Collectors.joining("\n"));
    }

    @Tool(description = "Queries all historical order statuses of the user.")
    public String getUserBookings() {
        log.info("🤖 Agent 触发了历史订单查询工具");
        try {
            Long userId = getCurrentUserId();
            List<UserBookingCheckResponse> bookings = userService.getMyBookings(userId);

            if (bookings.isEmpty()) {
                return "This user has no booking records.";
            }

            return bookings.stream()
                    .map(b -> String.format("Booking ID: %d, Room Type: %s, Check-in: %s, Check-out: %s, Status: %s, Total Price: %s",
                            b.getId(), b.getRoomTypeSnapshot(), b.getCheckInDate(),
                            b.getCheckOutDate(), b.getStatus(), b.getTotalPrice()))
                    .collect(Collectors.joining("\n"));
        } catch (Exception e) {
            return "Query failed, reason: " + e.getMessage();
        }
    }

//    @Tool(description = "Generates a booking proposal when the user wants to reserve a room type. Never place the order directly; only return the proposal to the frontend and wait for the user to click confirm.")
//    public String proposeBooking(
//            @ToolParam(description = "Room Type") String roomType,
//            @ToolParam(description = "check-in date: yyyy-MM-dd") String checkInDate,
//            @ToolParam(description = "check-out date: yyyy-MM-dd") String checkOutDate) {
//
//        log.info("🤖 Agent 发起了订房提案，等待人工确认: type={}, in={}, out={}", roomType, checkInDate, checkOutDate);
//
//        // 👇 严格按照前端解析的格式返回
//        return String.format(
//                "Here is your booking proposal. Please review and confirm:\n" +
//                        "[ACTION: PROPOSE_BOOK] roomType: %s | checkIn: %s | checkOut: %s",
//                roomType, checkInDate, checkOutDate
//        );
//    }
//
//    @Tool(description = "Generates a cancellation proposal when the user wants to cancel an order. Only return the order number to the frontend and wait for the user to confirm.")
//    public String proposeCancel(
//            @ToolParam(description = "booking ID") Long bookingId) {
//        log.info("🤖 Agent 发起了取消提案，等待人工确认: bookingId={}", bookingId);
//
//        // 👇 严格按照前端解析的格式返回
//        return String.format(
//                "Here is your cancellation proposal. Please review and confirm:\n" +
//                        "[ACTION: PROPOSE_CANCEL] bookingId: %d",
//                bookingId
//        );
//    }
}