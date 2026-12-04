package com.taskflow.platform.security;

import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Date;

/**
 * 使用 Redis 维护 JWT 退出登录黑名单。
 * Redis 不可用时降级放行，保证核心业务可用，同时记录告警。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TokenBlacklistService {

    private static final String KEY_PREFIX = "auth:blacklist:";
    private final StringRedisTemplate redisTemplate;

    public boolean isBlacklisted(String jti) {
        if (jti == null) {
            return true;
        }
        try {
            return Boolean.TRUE.equals(redisTemplate.hasKey(KEY_PREFIX + jti));
        } catch (RuntimeException ex) {
            log.debug("Redis unavailable when checking token blacklist: {}", ex.getMessage());
            return false;
        }
    }

    public void blacklist(Claims claims) {
        Date expiration = claims.getExpiration();
        if (expiration == null || claims.getId() == null) {
            return;
        }
        Duration ttl = Duration.between(Instant.now(), expiration.toInstant());
        if (ttl.isNegative() || ttl.isZero()) {
            return;
        }
        try {
            redisTemplate.opsForValue().set(KEY_PREFIX + claims.getId(), "1", ttl);
        } catch (RuntimeException ex) {
            log.warn("Redis unavailable, token could not be blacklisted: {}", ex.getMessage());
        }
    }
}
