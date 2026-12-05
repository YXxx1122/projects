package com.hotel_booking.service;

import com.hotel_booking.dto.ChatRequestDto;
import com.hotel_booking.dto.ChatResponseDto;
import jakarta.validation.Valid;
import reactor.core.publisher.Flux;

public interface IRagService {
    ChatResponseDto askQuestion(@Valid ChatRequestDto requestDto);

    Flux<String> streamQuestionAnswer(@Valid ChatRequestDto requestDto);
}
