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
 * 管理端登录拦截器
 *
 * 每个 /admin/** 请求进来，先在这里过一遍：
 *   1. 取出令牌（兼容两种写法：header 里的 token，或 Authorization: Bearer xxx）
 *   2. 用【管理端密钥】验签
 *   3. 验不过 → 直接写回 401，请求到此为止，Controller 根本不会被执行
 *   4. 验过了 → 把 id 写进 ThreadLocal，放行
 *   5. 请求结束 → 清理 ThreadLocal
 */
@Component
@RequiredArgsConstructor
public class AdminTokenInterceptor implements HandlerInterceptor {

    private final JwtUtil jwtUtil;
    private final ObjectMapper objectMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        // 浏览器跨域时会先发 OPTIONS 预检请求，它不带令牌，直接放行
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        // 兼容两种传令牌的方式，前端用哪种都能跑
        String token = request.getHeader("token");
        if (token == null) {
            token = request.getHeader("Authorization");
            if (token != null && token.startsWith("Bearer ")) {
                token = token.substring(7);
            }
        }

        // 注意：这里用的是 parseAdminToken —— 用户端令牌拿到这里必然解析失败
        Claims claims = jwtUtil.parseAdminToken(token);
        if (claims == null) {
            writeUnauthorized(response);
            return false;
        }

        // 把当前登录人 id 放进上下文，后面的 Service 直接取，不用层层传参
        BaseContext.setCurrentId(((Number) claims.get("id")).longValue());
        return true;
    }

    /**
     * 请求结束（无论成功还是抛异常）都会执行。
     * 必须清理，否则线程被复用时，下一个请求会读到上一个用户的 id。
     */
    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        BaseContext.clear();
    }

    /**
     * 写回未登录响应
     *
     * 注意 HTTP 状态码故意设成 200：真正的状态放在响应体的 code 字段里。
     * 这样前端 axios 不会走 error 分支，统一在响应拦截器里按 code 判断，
     * 业务代码只需要处理一种响应格式。
     */
    private void writeUnauthorized(HttpServletResponse response) throws Exception {
        response.setStatus(200);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write(objectMapper.writeValueAsString(Result.error(401, "登录已失效，请重新登录")));
    }
}
