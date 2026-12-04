package com.taskflow.platform.security;

import com.taskflow.platform.config.AppProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private JwtService jwtService;
    private UserPrincipal principal;

    @BeforeEach
    void setUp() {
        AppProperties properties = new AppProperties();
        properties.getJwt().setSecret("test-secret-for-jwt-unit-tests-0123456789-abcdefghijklmnopqrstuvwxyz");
        properties.getJwt().setIssuer("taskflow-test");
        properties.getJwt().setExpirationSeconds(3600);
        jwtService = new JwtService(properties);
        jwtService.init();
        principal = new UserPrincipal(42L, "lina", "encoded", "李娜", null, "设计部",
                true, Set.of("MEMBER"), Set.of("TASK_VIEW", "TASK_CREATE"));
    }

    @Test
    void shouldIssueAndParseToken() {
        JwtService.IssuedToken issued = jwtService.issue(principal);
        Claims claims = jwtService.parse(issued.token());

        assertThat(claims.getSubject()).isEqualTo("lina");
        assertThat(claims.get("uid", Long.class)).isEqualTo(42L);
        assertThat(claims.getIssuer()).isEqualTo("taskflow-test");
        assertThat(claims.getId()).isEqualTo(issued.jti());
        assertThat(claims.getExpiration()).isAfter(new java.util.Date());
    }

    @Test
    void shouldRejectTamperedToken() {
        JwtService.IssuedToken issued = jwtService.issue(principal);
        String tampered = issued.token().substring(0, issued.token().length() - 3) + "abc";

        assertThatThrownBy(() -> jwtService.parse(tampered)).isInstanceOf(JwtException.class);
    }

    @Test
    void shouldRejectShortSecret() {
        AppProperties properties = new AppProperties();
        properties.getJwt().setSecret("too-short");
        JwtService insecure = new JwtService(properties);
        assertThatThrownBy(insecure::init).isInstanceOf(IllegalStateException.class);
    }
}
