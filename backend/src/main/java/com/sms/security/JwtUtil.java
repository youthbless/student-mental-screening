package com.sms.security;

import com.sms.common.BizException;
import com.sms.common.ResultCode;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * JWT 生成与解析
 */
@Component
public class JwtUtil {

    @Value("${jwt.secret}")
    private String secret;

    @Value("${jwt.expire-hours:24}")
    private long expireHours;

    private SecretKey key() {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    public String generateToken(Long userId, String username, String role, String realName) {
        return generateToken(userId, username, role, realName, 0L);
    }

    public String generateToken(Long userId, String username, String role, String realName, Long tokenVersion) {
        Date now = new Date();
        Date expire = new Date(now.getTime() + expireHours * 3600_000L);
        return Jwts.builder()
                .subject(username)
                .claim("userId", userId)
                .claim("role", role)
                .claim("realName", realName == null ? "" : realName)
                .claim("tokenVersion", tokenVersion)
                .issuedAt(now)
                .expiration(expire)
                .signWith(key())
                .compact();
    }

    public CurrentUser parseToken(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(key())
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            Long userId = claims.get("userId", Long.class);
            String role = claims.get("role", String.class);
            String realName = claims.get("realName", String.class);
            Long tokenVersion = claims.get("tokenVersion", Long.class);
            if (userId == null || role == null || tokenVersion == null) {
                throw new BizException(ResultCode.UNAUTHORIZED);
            }
            return new CurrentUser(userId, claims.getSubject(), role, realName, tokenVersion);
        } catch (JwtException | IllegalArgumentException e) {
            throw new BizException(ResultCode.UNAUTHORIZED);
        }
    }
}
