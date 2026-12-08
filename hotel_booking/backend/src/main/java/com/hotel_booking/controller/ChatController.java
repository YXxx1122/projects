package com.hotel_booking.controller;

import com.hotel_booking.dto.chat.ChatRequestDto;
import com.hotel_booking.dto.chat.ChatResponseDto;
import com.hotel_booking.security.user.UserDetails;
import com.hotel_booking.service.IRagService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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
            @AuthenticationPrincipal UserDetails userDetails,
            @Valid @RequestBody ChatRequestDto requestDto
    ) {
        ChatResponseDto chatResponseDto = ragService.askQuestion(requestDto, userDetails.getId());
        return ResponseEntity.ok(chatResponseDto);
    }

    @PostMapping(value = "/stream", produces = org.springframework.http.MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> streamQuestion(
            @AuthenticationPrincipal UserDetails userDetails,
            @Valid @RequestBody ChatRequestDto requestDto
    ){
        return ragService.streamQuestionAnswer(requestDto, userDetails.getId());
    }
}
