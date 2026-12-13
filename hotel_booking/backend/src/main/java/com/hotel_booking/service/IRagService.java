package com.hotel_booking.service;

import com.hotel_booking.dto.chat.ChatRequestDto;
import com.hotel_booking.dto.chat.ChatResponseDto;
import jakarta.validation.Valid;
import reactor.core.publisher.Flux;

public interface IRagService {
    ChatResponseDto askQuestion(@Valid ChatRequestDto requestDto, Long userId);

//    Flux<String> streamQuestionAnswer(@Valid ChatRequestDto requestDto, Long userId);
}
