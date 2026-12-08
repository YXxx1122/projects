package com.hotel_booking;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

@SpringBootTest
class HotelBookingApplicationTests {

    @Test
    void contextLoads() {
    }

    @Test
    void generateHashes() {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        System.out.println("user1  -> " + encoder.encode("user1"));
        System.out.println("user2  -> " + encoder.encode("user2"));
        System.out.println("admin -> " + encoder.encode("admin"));
    }


//    @Autowired
//    private ChatClient chatClient;
//
//    @GetMapping("/test-chat")
//    public String testChat() {
//        return chatClient.prompt().user("你好").call().content();
//    }

}
