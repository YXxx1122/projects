package com.hotel_booking;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;

@SpringBootTest
class HotelBookingApplicationTests {

//    @Test
//    void contextLoads() {
//    }
//
//    @Test
//    void generateHashes() {
//        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
//        System.out.println("user1  -> " + encoder.encode("user1"));
//        System.out.println("user2  -> " + encoder.encode("user2"));
//        System.out.println("admin1 -> " + encoder.encode("admin1"));
//    }


    @Autowired
    private ChatClient chatClient;

    @GetMapping("/test-chat")
    public String testChat() {
        return chatClient.prompt().user("你好").call().content();
    }

}
