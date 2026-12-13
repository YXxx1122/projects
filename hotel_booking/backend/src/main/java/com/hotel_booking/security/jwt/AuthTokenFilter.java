package com.hotel_booking.security.jwt;

import com.hotel_booking.security.admin.HotelAdminService;
import com.hotel_booking.security.user.HotelUserDetailsService;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Component
@RequiredArgsConstructor
public class AuthTokenFilter extends OncePerRequestFilter {

    private final JwtUtils jwtUtils;
    private final HotelUserDetailsService userDetailsService;
    private final HotelAdminService adminDetailsService;

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                    @NonNull HttpServletResponse response,
                                    @NonNull FilterChain filterChain) throws ServletException, IOException {
        try {
            String jwt = parseJwt(request);
            // 只有带了 token 才处理；没带就放行，让后面的 authorize 规则决定 401
            if (StringUtils.hasText(jwt)) {
                jwtUtils.validateToken(jwt);  // 失败抛 JwtException，被下面 catch
                String username = jwtUtils.getUsernameFromToken(jwt);
                List<String> roles = jwtUtils.getRolesFromToken(jwt);

                // 按角色选对应的 UserDetailsService
                org.springframework.security.core.userdetails.UserDetailsService service = roles != null && roles.contains("ROLE_ADMIN")
                        ? adminDetailsService
                        : userDetailsService;

                UserDetails userDetails = service.loadUserByUsername(username);

                var auth = new UsernamePasswordAuthenticationToken(
                        userDetails, null, userDetails.getAuthorities());
                auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContextHolder.getContext().setAuthentication(auth);
            }
        } catch (JwtException e) {
            // token 非法/过期：直接 401，不再往下走
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"error\":\"Invalid or expired token\"}");
            return;

//            // 👇 关键修改：不要直接返回 401，只清理上下文，让请求继续走！
//            SecurityContextHolder.clearContext();
//            // 如果你为了方便调试，可以在控制台打印一下异常，但千万别给 response 写 401
//            System.out.println("Token 无效或过期，已忽略: " + e.getMessage());

        } catch (Exception e) {
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"error\":\"Authentication failed\"}");
            return;

//            SecurityContextHolder.clearContext();
//            System.out.println("认证发生未知异常，已忽略: " + e.getMessage());
        }
//        // 关键：没有 return 的分支必须继续走链，否则请求会挂在这
        filterChain.doFilter(request, response);
    }

    private String parseJwt(HttpServletRequest request) {
        String headerAuth = request.getHeader("Authorization");
        if (StringUtils.hasText(headerAuth) && headerAuth.startsWith("Bearer ")) {
            return headerAuth.substring(7);
        }
        return null;
    }
}