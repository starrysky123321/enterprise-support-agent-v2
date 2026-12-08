package com.enterprisesupport.knowledge.domain.iam.service;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Service
public class JwtTokenService {
    private final JwtProperties properties;
    private final StringRedisTemplate redis;
    private final SecretKey key;
    public JwtTokenService(JwtProperties properties, StringRedisTemplate redis) {
        this.properties = properties; this.redis = redis;
        if (JwtProperties.DEV_SECRET.equals(properties.secret()) || JwtProperties.COMPOSE_DEV_SECRET.equals(properties.secret())) {
            org.slf4j.LoggerFactory.getLogger(JwtTokenService.class).warn("JWT is using a publicly known development secret; configure KNOWLEDGE_JWT_SECRET before production use");
        }
        this.key = Keys.hmacShaKeyFor(properties.secret().getBytes(StandardCharsets.UTF_8));
    }
    public record JwtClaims(UUID accountId, String username, List<String> roles, String jti, String type, Instant expiresAt) { }
    public String generateAccessToken(UUID id, String username, List<String> roles) {
        return build(id, username, roles, "access", properties.accessTokenTtlSeconds());
    }
    public String generateRefreshToken(UUID id) {
        String token = build(id, null, null, "refresh", properties.refreshTokenTtlSeconds());
        JwtClaims claims = parse(token);
        try { redis.opsForValue().set("auth:refresh:" + claims.jti(), id.toString(), Duration.ofSeconds(properties.refreshTokenTtlSeconds())); }
        catch (Exception ex) { throw unavailable(); }
        return token;
    }
    private String build(UUID id, String username, List<String> roles, String type, long ttl) {
        Instant now = Instant.now();
        var builder = Jwts.builder().issuer(properties.issuer()).subject(id.toString()).id(UUID.randomUUID().toString())
                .issuedAt(Date.from(now)).expiration(Date.from(now.plusSeconds(ttl))).claim("type", type);
        if (username != null) builder.claim("username", username);
        if (roles != null) builder.claim("roles", roles);
        return builder.signWith(key, Jwts.SIG.HS256).compact();
    }
    public JwtClaims parse(String token) {
        var c = Jwts.parser().verifyWith(key).requireIssuer(properties.issuer()).build().parseSignedClaims(token).getPayload();
        String type = c.get("type", String.class);
        if ((!"access".equals(type) && !"refresh".equals(type)) || c.getId() == null || c.getExpiration() == null) throw new IllegalArgumentException("Invalid token claims");
        Object raw = c.get("roles");
        List<String> roles = raw instanceof List<?> list ? list.stream().map(String.class::cast).toList() : List.of();
        return new JwtClaims(UUID.fromString(c.getSubject()), c.get("username", String.class), roles, c.getId(), type, c.getExpiration().toInstant());
    }
    public boolean isBlacklisted(String jti) {
        try { return Boolean.TRUE.equals(redis.hasKey("auth:blacklist:" + jti)); }
        catch (Exception ex) { throw unavailable(); }
    }
    public void blacklist(JwtClaims claims) {
        long ttl = Math.max(1, Duration.between(Instant.now(), claims.expiresAt()).toSeconds());
        try { redis.opsForValue().set("auth:blacklist:" + claims.jti(), "1", Duration.ofSeconds(ttl)); }
        catch (Exception ex) { throw unavailable(); }
    }
    public boolean consumeRefresh(JwtClaims claims) {
        if (!"refresh".equals(claims.type())) return false;
        try {
            String value = redis.opsForValue().getAndDelete("auth:refresh:" + claims.jti());
            return claims.accountId().toString().equals(value);
        } catch (Exception ex) { throw unavailable(); }
    }
    private ResponseStatusException unavailable() { return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Token store unavailable"); }
}
