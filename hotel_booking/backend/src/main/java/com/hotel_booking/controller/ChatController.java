package com.hotel_booking.controller;

import com.hotel_booking.dto.ChatRequestDto;
import com.hotel_booking.dto.ChatResponseDto;
import com.hotel_booking.service.IRagService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

@RestController
@RequiredArgsConstructor
@RequestMapping("/chat")
public class ChatController {

    private final IRagService ragService;

    @PostMapping("/query")
    public ResponseEntity<ChatResponseDto> askQuestion(
            @Valid @RequestBody ChatRequestDto requestDto
    ) {
        ChatResponseDto chatResponseDto = ragService.askQuestion(requestDto);
        return ResponseEntity.ok(chatResponseDto);

    }

    @PostMapping(value = "/stream", produces = org.springframework.http.MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> streamQuestion(
            @Valid @RequestBody ChatRequestDto requestDto
    ){
        return ragService.streamQuestionAnswer(requestDto);
    }
}
