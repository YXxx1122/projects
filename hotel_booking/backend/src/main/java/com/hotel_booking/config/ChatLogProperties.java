package com.hotel_booking.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "app.chat-log")
public class ChatLogProperties {

    /** 是否启用对话历史落盘（默认关闭） */
    private boolean enabled = false;

    /** 输出目录，每个 conversation 一个文件 */
    private String dir = "./chat-logs";
}