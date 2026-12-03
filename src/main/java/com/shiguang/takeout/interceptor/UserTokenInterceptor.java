package com.shiguang.takeout.interceptor;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shiguang.takeout.common.BaseContext;
import com.shiguang.takeout.common.JwtUtil;
import com.shiguang.takeout.common.Result;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.nio.charset.StandardCharsets;

/**
 * 用户端登录拦截器
 *
 * 和管理端拦截器几乎是同一份代码，只有一处关键差别：
 *   这里调的是 jwtUtil.parseUserToken(token)，用的是【用户端密钥】。
 *
 * 正因为密钥不同，把管理端令牌拿来调 /user/** 接口，验签会失败 → 401。
 * 这就是「双密钥隔离」：不靠判断字段，靠密码学。
 */
@Component
@RequiredArgsConstructor
public class UserTokenInterceptor implements HandlerInterceptor {

    private final JwtUtil jwtUtil;
    private final ObjectMapper objectMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        String token = request.getHeader("token");
        if (token == null) {
            token = request.getHeader("Authorization");
            if (token != null && token.startsWith("Bearer ")) {
                token = token.substring(7);
            }
        }

        Claims claims = jwtUtil.parseUserToken(token);
        if (claims == null) {
            writeUnauthorized(response);
            return false;
        }

        BaseContext.setCurrentId(((Number) claims.get("id")).longValue());
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        BaseContext.clear();
    }

    private void writeUnauthorized(HttpServletResponse response) throws Exception {
        response.setStatus(200);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write(objectMapper.writeValueAsString(Result.error(401, "登录已失效，请重新登录")));
    }
}
