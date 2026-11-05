package com.hotel_booking.utils;

import lombok.extern.slf4j.Slf4j;
import org.springframework.web.multipart.MultipartFile;
import javax.sql.rowset.serial.SerialBlob;
import java.sql.Blob;
import java.sql.SQLException;
import java.util.Base64;

@Slf4j
public class Utils {

    private Utils() {
        throw new IllegalStateException("Utility class");
    }

    /**
     * 1. 将数据库 Blob 转换为 Base64 字符串
     */
    public static String blobToBase64(Blob blob) {
        if (blob == null) {
            return null;
        }
        try {
            int blobLength = (int) blob.length();
            byte[] blobAsBytes = blob.getBytes(1, blobLength);
            return Base64.getEncoder().encodeToString(blobAsBytes);
        } catch (SQLException e) {
            log.error("Blob 转换 Base64 失败", e);
            return null;
        }
    }

    /**
     * 2. 将 Base64 字符串转换为 Blob
     */
    public static Blob base64ToBlob(String base64Str) {
        if (base64Str == null || base64Str.trim().isEmpty()) {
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

    /**
     * 3. 将前端上传的文件 (MultipartFile) 转换为 Blob
     */
    public static Blob multipartFileToBlob(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return null;
        }
        try {
            byte[] bytes = file.getBytes();
            return new SerialBlob(bytes);
        } catch (Exception e) {
            log.error("文件转换 Blob 失败", e);
            return null;
        }
    }
}
