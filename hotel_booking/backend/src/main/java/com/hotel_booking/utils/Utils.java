package com.hotel_booking.utils;

import lombok.extern.slf4j.Slf4j;
import javax.sql.rowset.serial.SerialBlob;
import java.sql.Blob;
import java.sql.SQLException;
import java.util.Base64;

@Slf4j
public class Utils {

    // 私有化构造方法，禁止实例化工具类
    private Utils() {
        throw new IllegalStateException("utility class");
    }

    /**
     * 将数据库 Blob 转换为 Base64 字符串
     */
    public static String blobToBase64(Blob blob) {
        if (blob == null) {
            return null;
        }
        try {
            // 获取字节数组并编码
            int blobLength = (int) blob.length();
            byte[] blobAsBytes = blob.getBytes(1, blobLength);
            return Base64.getEncoder().encodeToString(blobAsBytes);
        } catch (SQLException e) {
            // 内部统一处理异常并记录日志，不抛出，保证上层业务不断流
            log.error("Blob 转换 Base64 失败", e);
            return null;
        }
    }

    /**
     * 将 Base64 字符串转换为 Blob（供以后存图使用）
     */
    public static Blob base64ToBlob(String base64Str) {
        if (base64Str == null || base64Str.isEmpty()) {
            return null;
        }
        try {
            byte[] bytes = Base64.getDecoder().decode(base64Str);
            return new SerialBlob(bytes);
        } catch (Exception e) {
            log.error("Base64 转换 Blob 失败", e);
            return null;
        }
    }
}
