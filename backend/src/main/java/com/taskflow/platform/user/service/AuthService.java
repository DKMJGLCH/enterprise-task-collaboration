package com.taskflow.platform.user.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.taskflow.platform.common.exception.BusinessException;
import com.taskflow.platform.common.util.RequestUtils;
import com.taskflow.platform.log.entity.OperationLog;
import com.taskflow.platform.log.service.OperationLogService;
import com.taskflow.platform.security.JwtService;
import com.taskflow.platform.security.SecurityUtils;
import com.taskflow.platform.security.TokenBlacklistService;
import com.taskflow.platform.security.UserPrincipal;
import com.taskflow.platform.user.dto.LoginRequest;
import com.taskflow.platform.user.dto.LoginResponse;
import com.taskflow.platform.user.dto.UserProfile;
import com.taskflow.platform.user.dto.UserResponse;
import com.taskflow.platform.user.entity.User;
import com.taskflow.platform.user.repository.UserRepository;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private static final String BEARER_PREFIX = "Bearer ";

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final TokenBlacklistService tokenBlacklistService;
    private final OperationLogService operationLogService;
    private final ObjectMapper objectMapper;

    @Transactional
    public LoginResponse login(LoginRequest request, HttpServletRequest httpRequest) {
        long startedAt = System.currentTimeMillis();
        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.getUsername().trim(), request.getPassword()));
            UserPrincipal principal = (UserPrincipal) authentication.getPrincipal();
            User user = userRepository.findWithRolesByUsername(principal.getUsername())
                    .orElseThrow(() -> BusinessException.unauthorized("账号不存在或已被停用"));
            user.setLastLoginAt(LocalDateTime.now());
            userRepository.save(user);
            JwtService.IssuedToken issuedToken = jwtService.issue(principal);
            UserProfile profile = UserResponse.profile(user);
            recordLogin(httpRequest, user.getId(), user.getUsername(), true,
                    null, HttpStatus.OK.value(), startedAt);
            return new LoginResponse(issuedToken.token(), "Bearer", jwtService.expirationSeconds(),
                    issuedToken.expiresAt(), profile);
        } catch (DisabledException ex) {
            recordLogin(httpRequest, null, request.getUsername(), false,
                    "账号已停用", HttpStatus.UNAUTHORIZED.value(), startedAt);
            throw BusinessException.unauthorized("账号已被停用，请联系管理员");
        } catch (BadCredentialsException ex) {
            recordLogin(httpRequest, null, request.getUsername(), false,
                    "用户名或密码错误", HttpStatus.UNAUTHORIZED.value(), startedAt);
            throw BusinessException.unauthorized("用户名或密码错误");
        } catch (AuthenticationException ex) {
            recordLogin(httpRequest, null, request.getUsername(), false,
                    "认证失败", HttpStatus.UNAUTHORIZED.value(), startedAt);
            throw BusinessException.unauthorized("登录失败，请检查账号状态");
        }
    }

    @Transactional(readOnly = true)
    public UserProfile me() {
        UserPrincipal principal = SecurityUtils.requireUser();
        User user = userRepository.findWithRolesById(principal.getId())
                .orElseThrow(() -> BusinessException.unauthorized("账号不存在"));
        return UserResponse.profile(user);
    }

    public void logout(HttpServletRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (!StringUtils.hasText(header) || !header.startsWith(BEARER_PREFIX)) {
            return;
        }
        try {
            Claims claims = jwtService.parse(header.substring(BEARER_PREFIX.length()).trim());
            tokenBlacklistService.blacklist(claims);
        } catch (JwtException | IllegalArgumentException ex) {
            log.debug("Logout with invalid token ignored: {}", ex.getMessage());
        }
    }

    private void recordLogin(HttpServletRequest request, Long userId, String username,
                             boolean success, String error, int status, long startedAt) {
        try {
            String params = objectMapper.writeValueAsString(Map.of("username", username));
            OperationLog logEntry = OperationLog.builder()
                    .userId(userId)
                    .username(username)
                    .module("认证")
                    .action("用户登录")
                    .requestMethod(request.getMethod())
                    .requestUri(request.getRequestURI())
                    .requestParams(params)
                    .ip(RequestUtils.clientIp(request))
                    .userAgent(RequestUtils.truncate(request.getHeader("User-Agent"), 500))
                    .httpStatus(status)
                    .success(success)
                    .errorMessage(error)
                    .durationMs(System.currentTimeMillis() - startedAt)
                    .build();
            operationLogService.save(logEntry);
        } catch (Exception ex) {
            log.warn("Unable to record login audit: {}", ex.getMessage());
        }
    }
}
