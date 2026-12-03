package com.shiguang.takeout.common;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * JWT 工具类
 *
 * 核心设计：管理端和用户端用两把不同的密钥（admin-secret / user-secret）。
 *
 * 为什么必须分开？
 *   如果两端共用一个密钥，用户在用户端拿到的令牌，可以直接拿去调管理端接口 —— 越权。
 *   密钥不同，签名就对不上，交叉使用必然验签失败。
 *   这种隔离靠的是密码学，而不是「判断一下 type 字段」那种可以被绕过的做法。
 */
@Component
public class JwtUtil {

    @Value("${takeout.jwt.admin-secret}")
    private String adminSecret;

    @Value("${takeout.jwt.user-secret}")
    private String userSecret;

    @Value("${takeout.jwt.expire}")
    private long expire;

    private SecretKey adminKey;
    private SecretKey userKey;

    /**
     * 启动时把字符串密钥转成 SecretKey。
     * 注意：HS256 要求密钥至少 32 字节（256 位），否则这里会直接抛 WeakKeyException，
     * 应用启动失败 —— 这是好事，能在开发阶段就发现弱密钥。
     */
    @PostConstruct
    public void init() {
        this.adminKey = Keys.hmacShaKeyFor(adminSecret.getBytes(StandardCharsets.UTF_8));
        this.userKey = Keys.hmacShaKeyFor(userSecret.getBytes(StandardCharsets.UTF_8));
    }

    /** 生成管理端令牌：把 id、账号、姓名、身份类型写进载荷 */
    public String createAdminToken(Long id, String username, String name) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("id", id);
        claims.put("username", username);
        claims.put("name", name);
        claims.put("type", "admin");
        return build(claims, adminKey);
    }

    /** 生成用户端令牌：用户端只需要 id */
    public String createUserToken(Long id) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("id", id);
        claims.put("type", "user");
        return build(claims, userKey);
    }

    /**
     * 组装并签名
     *
     * 注意：载荷是 Base64Url 编码，不是加密。
     * 任何人拿到令牌都能解开看到 id 和 username —— 所以绝不能往里面放密码。
     * 签名只能保证「没被改过」，不能保证「没人看得见」。
     */
    private String build(Map<String, Object> claims, SecretKey key) {
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .setClaims(claims)
                .setIssuedAt(new Date(now))
                .setExpiration(new Date(now + expire))
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }

    /** 解析管理端令牌，失败返回 null */
    public Claims parseAdminToken(String token) {
        return parse(token, adminKey);
    }

    /** 解析用户端令牌，失败返回 null */
    public Claims parseUserToken(String token) {
        return parse(token, userKey);
    }

    /**
     * 校验并解析
     *
     * 过期、签名不对、格式错误、密钥不匹配 —— 全部归为一种结果：null。
     * 故意不抛异常：调用方（拦截器）只需要判断「有没有解析出载荷」，
     * 不用为六七种异常各写一个 catch。
     */
    private Claims parse(String token, SecretKey key) {
        if (token == null || token.isBlank()) {
            return null;
        }
        try {
            return Jwts.parserBuilder()
                    .setSigningKey(key)
                    .build()
                    .parseClaimsJws(token)
                    .getBody();
        } catch (Exception e) {
            return null;
        }
    }
}
