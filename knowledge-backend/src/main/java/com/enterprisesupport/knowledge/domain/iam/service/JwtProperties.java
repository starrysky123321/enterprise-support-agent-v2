package com.enterprisesupport.knowledge.domain.iam.service;
import org.springframework.boot.context.properties.ConfigurationProperties;
@ConfigurationProperties("knowledge.jwt")
public record JwtProperties(String secret, long accessTokenTtlSeconds, long refreshTokenTtlSeconds, String issuer) {
    public static final String DEV_SECRET = "development-only-change-this-secret-32-bytes-minimum";
    public static final String COMPOSE_DEV_SECRET = "change-me-in-production-jwt-secret-32bytes-min";
    public JwtProperties {
        if (secret == null) secret = DEV_SECRET;
        if (secret.getBytes(java.nio.charset.StandardCharsets.UTF_8).length < 32) throw new IllegalArgumentException("JWT secret must be at least 32 bytes");
        if (accessTokenTtlSeconds == 0) accessTokenTtlSeconds = 1800;
        if (refreshTokenTtlSeconds == 0) refreshTokenTtlSeconds = 604800;
        if (accessTokenTtlSeconds < 0 || refreshTokenTtlSeconds < 0) throw new IllegalArgumentException("JWT TTL must be positive");
        if (issuer == null || issuer.isBlank()) issuer = "enterprise-support-platform";
    }
}
