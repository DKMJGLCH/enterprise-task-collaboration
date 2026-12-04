package com.taskflow.platform.log.aspect;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.taskflow.platform.common.exception.BusinessException;
import com.taskflow.platform.common.util.RequestUtils;
import com.taskflow.platform.log.entity.OperationLog;
import com.taskflow.platform.log.service.OperationLogService;
import com.taskflow.platform.security.SecurityUtils;
import com.taskflow.platform.security.UserPrincipal;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.validation.BindingResult;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 统一记录写操作审计日志。日志失败绝不阻断业务请求。
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class OperationLogAspect {

    private static final int MAX_PARAM_LENGTH = 4000;
    private static final Set<String> SENSITIVE_KEYS = Set.of(
            "password", "oldpassword", "newpassword", "token", "authorization", "secret"
    );

    private final OperationLogService operationLogService;
    private final ObjectMapper objectMapper;

    @Around("@annotation(logOperation)")
    public Object around(ProceedingJoinPoint joinPoint, LogOperation logOperation) throws Throwable {
        long startedAt = System.currentTimeMillis();
        HttpServletRequest request = currentRequest();
        UserPrincipal principal = SecurityUtils.currentUser().orElse(null);
        String params = sanitizeArguments(joinPoint.getArgs());
        Object result = null;
        Throwable failure = null;
        int httpStatus = 200;
        try {
            result = joinPoint.proceed();
            if (request != null) {
                HttpServletResponse response = currentResponse();
                if (response != null) {
                    httpStatus = response.getStatus();
                }
            }
            return result;
        } catch (Throwable throwable) {
            failure = throwable;
            httpStatus = throwable instanceof BusinessException businessException
                    ? businessException.getStatus().value() : 500;
            throw throwable;
        } finally {
            try {
                OperationLog.OperationLogBuilder builder = OperationLog.builder()
                        .userId(principal == null ? null : principal.getId())
                        .username(principal == null ? "anonymous" : principal.getUsername())
                        .module(logOperation.module())
                        .action(logOperation.action())
                        .requestMethod(request == null ? null : request.getMethod())
                        .requestUri(request == null ? null : buildUri(request))
                        .requestParams(params)
                        .ip(request == null ? null : RequestUtils.clientIp(request))
                        .userAgent(request == null ? null : RequestUtils.truncate(request.getHeader("User-Agent"), 500))
                        .httpStatus(httpStatus)
                        .success(failure == null)
                        .errorMessage(failure == null ? null : RequestUtils.truncate(failure.getMessage(), 500))
                        .durationMs(System.currentTimeMillis() - startedAt);
                operationLogService.save(builder.build());
            } catch (Exception logException) {
                log.error("Failed to persist operation log: {}", logException.getMessage());
            }
        }
    }

    private String buildUri(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String query = request.getQueryString();
        return RequestUtils.truncate(query == null ? uri : uri + "?" + query, 500);
    }

    private HttpServletRequest currentRequest() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            return attributes.getRequest();
        }
        return null;
    }

    private HttpServletResponse currentResponse() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            return attributes.getResponse();
        }
        return null;
    }

    private String sanitizeArguments(Object[] args) {
        List<Object> serializable = new ArrayList<>();
        for (Object arg : args) {
            if (arg instanceof ServletRequest || arg instanceof ServletResponse
                    || arg instanceof MultipartFile || arg instanceof BindingResult
                    || arg instanceof Authentication) {
                continue;
            }
            serializable.add(arg);
        }
        if (serializable.isEmpty()) {
            return "[]";
        }
        try {
            JsonNode tree = objectMapper.valueToTree(serializable);
            maskSensitiveFields(tree);
            String json = objectMapper.writeValueAsString(tree);
            return RequestUtils.truncate(json, MAX_PARAM_LENGTH);
        } catch (Exception ex) {
            return "[[unserializable parameters]]";
        }
    }

    private void maskSensitiveFields(JsonNode node) {
        if (node instanceof ObjectNode objectNode) {
            List<String> fieldNames = new ArrayList<>();
            objectNode.fieldNames().forEachRemaining(fieldNames::add);
            for (String fieldName : fieldNames) {
                String normalized = fieldName.replace("_", "").toLowerCase(Locale.ROOT);
                if (SENSITIVE_KEYS.stream().anyMatch(normalized::contains)) {
                    objectNode.put(fieldName, "******");
                } else {
                    maskSensitiveFields(objectNode.get(fieldName));
                }
            }
        } else if (node.isArray()) {
            node.forEach(this::maskSensitiveFields);
        }
    }
}
