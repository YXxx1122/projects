package com.hotel_booking.config;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "app")
@Getter
@Setter
public class AppProperties {

    private RagProperties rag = new RagProperties();
    private MemoryProperties memory = new MemoryProperties();

    @Getter
    @Setter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class RagProperties {
        private int chunkSize = 600;
        private int minChunkSizeChars=350;
        private int minChunkLengthToEmbed=5;
        private int maxNumChunks=10000;
//        private int chunkOverlap = 100;
        private int topK = 5;
        private double similarityThreshold = 0.0;
    }

    @Getter
    @Setter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class MemoryProperties {
        private int maxMessages = 10;   // 历史窗口条数，默认给个比 10 更合理的值
    }
}