package com.agrimind.common.security;

import com.agrimind.common.exception.GlobalExceptionHandler;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * JWT 认证过滤器
 *
 * @author AgriMind
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtUtils jwtUtils;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${agrimind.jwt.header}")
    private String headerName;

    /** 不需要认证的路径 */
    private static final Set<String> WHITELIST = Set.of(
            "/api/auth/register",
            "/api/auth/login",
            "/api/upload/",
            "/uploads/",
            "/error"
    );

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse resp, FilterChain chain)
            throws ServletException, IOException {
        String path = req.getRequestURI();

        // 白名单放行(但不绕过 UserContext 的清理,防止脏数据残留到线程复用)
        if (isWhitelisted(path)) {
            try {
                chain.doFilter(req, resp);
            } finally {
                UserContext.clear();
            }
            return;
        }

        // 只对 /api/** 接口做认证
        if (!path.startsWith("/api/")) {
            chain.doFilter(req, resp);
            return;
        }

        String token = extractToken(req);
        if (!StringUtils.hasText(token)) {
            writeUnauthorized(resp, "未提供认证Token");
            return;
        }

        if (!jwtUtils.isValid(token)) {
            writeUnauthorized(resp, "Token无效或已过期");
            return;
        }

        try {
            Claims claims = jwtUtils.parseToken(token);
            Long userId = Long.parseLong(claims.getSubject());
            String username = claims.get("username", String.class);
            String role = claims.get("role", String.class);
            UserContext.set(new UserContext.LoginUser(userId, username, role));
            chain.doFilter(req, resp);
        } catch (Exception e) {
            log.warn("[JWT 解析失败] {}", e.getMessage());
            writeUnauthorized(resp, "Token解析失败");
        } finally {
            UserContext.clear();
        }
    }

    private boolean isWhitelisted(String path) {
        return WHITELIST.stream().anyMatch(w -> path.startsWith(w) || path.equals(w));
    }

    private String extractToken(HttpServletRequest req) {
        String header = req.getHeader(headerName);
        if (StringUtils.hasText(header) && header.startsWith("Bearer ")) {
            return header.substring(7);
        }
        return null;
    }

    private void writeUnauthorized(HttpServletResponse resp, String msg) throws IOException {
        resp.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        resp.setContentType("application/json;charset=UTF-8");
        Map<String, Object> body = new HashMap<>();
        body.put("code", 401);
        body.put("message", msg);
        body.put("data", null);
        resp.getWriter().write(objectMapper.writeValueAsString(body));
    }
}
