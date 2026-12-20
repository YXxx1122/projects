package com.hotel_booking.dto.chat;

import com.hotel_booking.dto.document.CitationDto;
import lombok.*;

import java.util.List;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ChatResponseDto {
    private String answer;
    private String conversationId;
    private Long responseTimeMs;
    private List<CitationDto> citations;
}
