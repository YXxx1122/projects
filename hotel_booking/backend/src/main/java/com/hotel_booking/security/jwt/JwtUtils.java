package com.hotel_booking.security.jwt;

import io.jsonwebtoken.*;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.SignatureException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Component;

import java.security.Key;
import java.util.Date;
import java.util.List;

@Component
public class JwtUtils {

    @Value("${auth.token.jwtSecret}")
    private String jwtSecret;

    @Value("${auth.token.expirationInMils}")
    private int expirationTime;

    /**
     * 生成 token。
     * 注意：不要强转 principal 为某个具体 UserDetails 类型，
     * 用 Authentication 的通用方法取信息，这样 user 和 admin 都能用。
     */
    public String generateTokenForUser(Authentication authentication) {
        // 角色列表，来自 authorities（HotelUserDetails 返回 ROLE_USER，HotelAdminDetails 返回 ROLE_ADMIN）
        List<String> roles = authentication.getAuthorities()
                .stream()
                .map(GrantedAuthority::getAuthority)
                .toList();

        // subject 用 username（你的 UserDetailsService 是按 username 查的，过滤器要按它反查）
        return Jwts.builder()
                .setSubject(authentication.getName())      // getName() 返回 username
                .claim("roles", roles)                     // 把角色写进 claim，过滤器据此选 service
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + expirationTime))
                .signWith(key(), SignatureAlgorithm.HS256)
                .compact();
    }

    private Key key() {
        return Keys.hmacShaKeyFor(Decoders.BASE64.decode(jwtSecret));
    }

    /** 从 token 取 username（subject） */
    public String getUsernameFromToken(String token) {
        return parseClaims(token).getSubject();
    }

    /** 从 token 取角色列表 */
    @SuppressWarnings("unchecked")
    public List<String> getRolesFromToken(String token) {
        return parseClaims(token).get("roles", List.class);
    }

    /** 解析并验签，失败抛 JwtException 子类 */
    public Claims parseClaims(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(key())
                .build()
                .parseClaimsJws(token)
                .getBody();
    }

    /**
     * 校验 token：合法返回 true；过期/签名错/格式错抛 JwtException。
     * 过滤器里 catch 这个异常统一返回 401。
     */
    public boolean validateToken(String token) {
        try {
            parseClaims(token);
            return true;
        } catch (ExpiredJwtException | UnsupportedJwtException | MalformedJwtException
                 | SignatureException | IllegalArgumentException e) {
            throw new JwtException(e.getMessage());
        }
    }
}