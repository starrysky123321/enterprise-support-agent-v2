package com.enterprisesupport.knowledge.domain.iam.api;

import com.enterprisesupport.knowledge.infrastructure.audit.AuditLog;
import com.enterprisesupport.knowledge.infrastructure.web.ApiResponse;
import com.enterprisesupport.knowledge.infrastructure.web.BusinessException;
import com.enterprisesupport.knowledge.infrastructure.web.ErrorCode;
import com.enterprisesupport.knowledge.domain.iam.port.AccountCatalog;
import com.enterprisesupport.knowledge.domain.iam.service.AccessGrant;
import com.enterprisesupport.knowledge.domain.iam.service.JwtProperties;
import com.enterprisesupport.knowledge.domain.iam.service.JwtTokenService;
import com.enterprisesupport.knowledge.domain.iam.service.RbacPermissionService;
import com.enterprisesupport.knowledge.domain.iam.api.RequirePermission;
import com.enterprisesupport.knowledge.domain.iam.service.AccountPasswords;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name = "knowledge.api-enabled", havingValue = "true", matchIfMissing = true)
@RequestMapping("/api/v2")
public class AuthV2Controller {
    private final AccountCatalog accounts; private final AccountPasswords passwords; private final JwtTokenService jwt;
    private final RbacPermissionService rbac; private final JwtProperties properties;
    public AuthV2Controller(AccountCatalog accounts, AccountPasswords passwords, JwtTokenService jwt, RbacPermissionService rbac, JwtProperties properties) {
        this.accounts = accounts; this.passwords = passwords; this.jwt = jwt; this.rbac = rbac; this.properties = properties;
    }
    public record Login(@NotBlank String username, @NotBlank String password) { }
    public record Refresh(@NotBlank String refreshToken) { }
    public record RoleRequest(@NotBlank String roleCode) { }
    public record Tokens(String accessToken, String refreshToken, long expiresIn, List<String> roles, List<String> permissions) { }
    public record Principal(UUID accountId, String username, List<String> roles, List<String> permissions) { }
    @PostMapping("/auth/login")
    public ApiResponse<Tokens> login(@Valid @RequestBody Login request) {
        var credentials = passwords.verify(request.username(), request.password());
        return ApiResponse.ok(issue(accounts.profile(credentials.id())));
    }
    private Tokens issue(AccountCatalog.Profile profile) {
        if (!profile.active()) throw new BusinessException(ErrorCode.UNAUTHORIZED);
        var effective = rbac.forAccount(profile.id());
        return new Tokens(jwt.generateAccessToken(profile.id(), profile.email(), effective.roles()), jwt.generateRefreshToken(profile.id()), properties.accessTokenTtlSeconds(), effective.roles(), effective.permissions());
    }
    private JwtTokenService.JwtClaims refreshClaims(String token) {
        try { var claims = jwt.parse(token); if (!"refresh".equals(claims.type())) throw new IllegalArgumentException(); return claims; }
        catch (RuntimeException invalid) { throw new BusinessException(ErrorCode.UNAUTHORIZED); }
    }
    @PostMapping("/auth/refresh")
    public ApiResponse<Tokens> refresh(@Valid @RequestBody Refresh request, HttpServletRequest http) {
        var claims = refreshClaims(request.refreshToken());
        JwtTokenService.JwtClaims access = null;
        String authorization = http.getHeader("Authorization");
        if (authorization != null && authorization.startsWith("Bearer ")) {
            try { access = jwt.parse(authorization.substring(7)); }
            catch (RuntimeException invalid) { throw new BusinessException(ErrorCode.UNAUTHORIZED); }
            if (!"access".equals(access.type()) || !claims.accountId().equals(access.accountId())) throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        if (!jwt.consumeRefresh(claims)) throw new BusinessException(ErrorCode.UNAUTHORIZED);
        if (access != null) jwt.blacklist(access);
        return ApiResponse.ok(issue(accounts.profile(claims.accountId())));
    }
    @PostMapping("/auth/logout")
    public ApiResponse<Void> logout(@Valid @RequestBody Refresh request, HttpServletRequest http) {
        var access = http.getAttribute("jwtClaims");
        if (!(access instanceof JwtTokenService.JwtClaims claims)) throw new BusinessException(ErrorCode.UNAUTHORIZED);
        var refresh = refreshClaims(request.refreshToken());
        if (!claims.accountId().equals(refresh.accountId())) throw new BusinessException(ErrorCode.FORBIDDEN);
        jwt.blacklist(claims);
        jwt.consumeRefresh(refresh);
        return ApiResponse.ok(null);
    }
    @GetMapping("/auth/me")
    public ApiResponse<Principal> me(@RequestAttribute(AccessGrant.ATTRIBUTE) AccessGrant grant, HttpServletRequest http) {
        var effective = rbac.resolve(grant);
        String username = (String) http.getAttribute("username");
        if (username == null && grant.accountId() != null) username = accounts.profile(grant.accountId()).email();
        return ApiResponse.ok(new Principal(grant.accountId(), username, effective.roles(), effective.permissions()));
    }
    @PostMapping("/rbac/accounts/{accountId}/roles")
    @RequirePermission("admin:manage")
    @AuditLog(action = "assign_role", resourceType = "account")
    public ApiResponse<Void> assignRole(@PathVariable UUID accountId, @Valid @RequestBody RoleRequest request, HttpServletRequest http) {
        http.setAttribute("resourceId", accountId.toString());
        rbac.assignRole(accountId, request.roleCode());
        return ApiResponse.ok(null);
    }
}
