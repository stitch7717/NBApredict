package com.nba.predict.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nba.predict.common.AppConstants;
import com.nba.predict.common.Result;
import com.nba.predict.common.ResultCode;
import com.nba.predict.common.UserContext;
import com.nba.predict.entity.User;
import com.nba.predict.mapper.UserMapper;
import com.nba.predict.util.JwtUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.servlet.HandlerInterceptor;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * 统一令牌校验拦截器：
 * 1) 解析 Authorization: Bearer <token>，校验签名与有效期；
 * 2) 未登录 401；普通用户访问管理员路径 403；
 * 3) 写入 UserContext 供业务层使用（请求结束清理）。
 */
@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {

    private static final String BEARER_PREFIX = "Bearer ";

    /** 仅管理员可访问的路径（相对 context-path） */
    private static final List<String> ADMIN_PATTERNS = List.of(
            "/record/**",
            "/odds/**",
            "/datasource/**",
            "/config/update",
            "/task/log",
            "/task/jobs/**",
            "/task/trigger/**",
            "/task/pause/**",
            "/task/resume/**",
            "/task/cron/**",
            "/admin/**"
    );

    private final JwtUtil jwtUtil;
    private final ObjectMapper objectMapper;
    private final UserMapper userMapper;
    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        // CORS 预检请求直接放行
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        String token = resolveToken(request);
        Map<String, Object> payload = jwtUtil.parse(token);
        if (payload == null) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED,
                    ResultCode.UNAUTHORIZED.getCode(), "未登录或登录已过期");
            return false;
        }

        Long userId = asLong(payload.get("userId"));
        String username = payload.get("username") != null ? String.valueOf(payload.get("username")) : null;
        String role = payload.get("role") != null ? String.valueOf(payload.get("role")) : null;
        if (userId == null || role == null) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED,
                    ResultCode.UNAUTHORIZED.getCode(), "未登录或登录已过期");
            return false;
        }

        // 实时核验账号状态：管理员禁用账号后，已有 JWT 立即失效
        User user = userMapper.selectById(userId);
        if (user == null) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED,
                    ResultCode.UNAUTHORIZED.getCode(), "账号不存在或已失效");
            return false;
        }
        if (user.getStatus() != null && user.getStatus() == 0) {
            writeError(response, HttpServletResponse.SC_FORBIDDEN,
                    ResultCode.FORBIDDEN.getCode(), "账号已被禁用，请联系管理员");
            return false;
        }

        String path = request.getServletPath();
        if (!AppConstants.ROLE_ADMIN.equalsIgnoreCase(role) && isAdminPath(path)) {
            writeError(response, HttpServletResponse.SC_FORBIDDEN,
                    ResultCode.FORBIDDEN.getCode(), "无权限访问");
            return false;
        }

        UserContext.set(userId, username, role);
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        UserContext.clear();
    }

    private String resolveToken(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith(BEARER_PREFIX)) {
            return header.substring(BEARER_PREFIX.length()).trim();
        }
        return null;
    }

    private boolean isAdminPath(String path) {
        if (path == null) {
            return false;
        }
        for (String pattern : ADMIN_PATTERNS) {
            if (pathMatcher.match(pattern, path)) {
                return true;
            }
        }
        return false;
    }

    private Long asLong(Object value) {
        if (value instanceof Number n) {
            return n.longValue();
        }
        if (value instanceof String s && !s.isBlank()) {
            try {
                return Long.parseLong(s);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private void writeError(HttpServletResponse response, int httpStatus, int code, String message) throws Exception {
        response.setStatus(httpStatus);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write(objectMapper.writeValueAsString(Result.error(code, message)));
    }
}
