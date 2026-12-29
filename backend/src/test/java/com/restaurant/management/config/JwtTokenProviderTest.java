package com.restaurant.management.config;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class JwtTokenProviderTest {

    @Test
    @DisplayName("Không cấu hình khóa: mỗi lần chạy một khóa riêng")
    void withoutASecretEachStartUsesItsOwnKey() {
        JwtTokenProvider first = new JwtTokenProvider("", 60_000);
        JwtTokenProvider second = new JwtTokenProvider("", 60_000);
        String token = first.generateToken("admin", "ROLE_ADMIN", "hash");

        assertThat(first.validateToken(token)).isTrue();
        assertThat(second.validateToken(token)).isFalse();
    }

    @Test
    @DisplayName("Có cấu hình khóa: token vẫn dùng được sau khi khởi động lại")
    void aConfiguredSecretSurvivesRestart() {
        String secret = "khoa-chi-dung-trong-test-dai-hon-32-ky-tu";
        String token = new JwtTokenProvider(secret, 60_000).generateToken("admin", "ROLE_ADMIN", "hash");

        assertThat(new JwtTokenProvider(secret, 60_000).getUsernameFromJwt(token)).isEqualTo("admin");
    }

    @Test
    @DisplayName("Token nhận ra mật khẩu đã đổi; token bản cũ không có dấu mật khẩu bị từ chối gọn")
    void tokenIsTiedToThePassword() {
        String secret = "khoa-chi-dung-trong-test-dai-hon-32-ky-tu";
        JwtTokenProvider provider = new JwtTokenProvider(secret, 60_000);
        String token = provider.generateToken("admin", "ROLE_ADMIN", "hash");
        String oldFormat = Jwts.builder().setSubject("admin")
                .signWith(Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8))).compact();

        assertThat(provider.matchesPassword(token, "hash")).isTrue();
        assertThat(provider.matchesPassword(token, "hash-moi")).isFalse();
        assertThat(provider.matchesPassword(oldFormat, "hash")).isFalse();
    }
}
