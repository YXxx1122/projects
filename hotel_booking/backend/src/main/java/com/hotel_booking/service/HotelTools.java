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
                .map(rt -> String.format("房型: %s, 价格: %s, 最大入住: %d人",
                        rt.getRoomType(), rt.getPrice(), rt.getTotalGuests()))
                .collect(Collectors.joining("\n"));
    }

    @Tool(description = "Queries all historical order statuses of the user.")
    public String getMyBookings() {
        log.info("🤖 Agent 触发了历史订单查询工具");
        try {
            Long userId = getCurrentUserId();
            List<UserBookingCheckResponse> bookings = userService.getMyBookings(userId);

            if (bookings.isEmpty()) {
                return "您目前没有任何预订记录。";
            }

            return bookings.stream()
                    .map(b -> String.format("订单ID: %d, 房型: %s, 入住: %s, 离店: %s, 状态: %s, 总价: %s",
                            b.getId(), b.getRoomTypeSnapshot(), b.getCheckInDate(),
                            b.getCheckOutDate(), b.getStatus(), b.getTotalPrice()))
                    .collect(Collectors.joining("\n"));
        } catch (Exception e) {
            return "查询失败，原因: " + e.getMessage();
        }
    }

//    @Tool(description = "【Propose Booking】当用户要预订房型时，调用此工具生成预订提案。绝对不要直接下单，只需返回提案给前端，等待用户点击确认。")
//    public String proposeBooking(
//            @ToolParam(description = "房型名称") String roomType,
//            @ToolParam(description = "入住日期 yyyy-MM-dd") String checkInDate,
//            @ToolParam(description = "退房日期 yyyy-MM-dd") String checkOutDate) {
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
//    @Tool(description = "【Propose Cancellation】当用户要取消订单时，调用此工具。只需返回订单号给前端，等待用户确认。")
//    public String proposeCancel(
//            @ToolParam(description = "订单 ID") Long bookingId) {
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