package com.hotel_booking.controller;

import com.hotel_booking.dto.LoginRequest;
import com.hotel_booking.security.jwt.JwtUtils;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequiredArgsConstructor
@Slf4j
public class AuthController {

    private final JwtUtils jwtUtils;

    // 注入两个 Provider
    private final DaoAuthenticationProvider userAuthProvider;
    private final DaoAuthenticationProvider adminAuthProvider;

    /**
     * 1. C端普通用户登录接口 (暴露在公网)
     */
    @PostMapping("/user/login")
    public ResponseEntity<?> userLogin(@Valid LoginRequest request) {
        try {
            // 1. 封装账号密码交给 Spring Security 校验
            Authentication authentication = userAuthProvider.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            request.getUsername(), request.getPassword()
                    )
            );

            // 2. 存入安全上下文
            SecurityContextHolder.getContext().setAuthentication(authentication);

            // 3. 生成 JWT 并返回
            String jwt = jwtUtils.generateTokenForUser(authentication);

            // 登录成功日志
            log.info("用户登录成功: username={}, role=USER", request.getUsername());

            return buildSuccessResponse(jwt);

        } catch (AuthenticationException e) {
            return buildErrorResponse(HttpStatus.UNAUTHORIZED, "用户名或密码错误");
        }
    }

    /**
     * 2. B端管理员登录接口 (仅限内网访问)
     */
    @PostMapping("/admin/login")
    public ResponseEntity<?> adminLogin(@Valid LoginRequest request) {
        try {
            // 1. 封装账号密码交给 Spring Security 校验
            Authentication authentication = adminAuthProvider.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            request.getUsername(), request.getPassword()
                    )
            );

            // 2. 存入安全上下文
            SecurityContextHolder.getContext().setAuthentication(authentication);

            // 3. 生成 JWT 并返回
            String jwt = jwtUtils.generateTokenForUser(authentication);

            // 登录成功日志
            log.info("管理员登录成功: username={}, role=ADMIN", request.getUsername());

            return buildSuccessResponse(jwt);

        } catch (AuthenticationException e) {
            return buildErrorResponse(HttpStatus.UNAUTHORIZED, "账号或密码错误");
        }
    }

    // --- 辅助方法，减少重复代码 ---

    private ResponseEntity<Map<String, String>> buildSuccessResponse(String jwt) {
        Map<String, String> response = new HashMap<>();
        response.put("message", "Login Successful");
        response.put("token", jwt);
        return ResponseEntity.ok(response);
    }

    private ResponseEntity<Map<String, String>> buildErrorResponse(HttpStatus status, String message) {
        Map<String, String> response = new HashMap<>();
        response.put("error", message);
        return ResponseEntity.status(status).body(response);
    }
}