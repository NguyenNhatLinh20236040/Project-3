package com.restaurant.management.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class JwtTokenProviderTest {

    @Test
    @DisplayName("Không cấu hình khóa: mỗi lần chạy một khóa riêng")
    void withoutASecretEachStartUsesItsOwnKey() {
        JwtTokenProvider first = new JwtTokenProvider("", 60_000);
        JwtTokenProvider second = new JwtTokenProvider("", 60_000);
        String token = first.generateToken("admin", "ROLE_ADMIN");

        assertThat(first.validateToken(token)).isTrue();
        assertThat(second.validateToken(token)).isFalse();
    }

    @Test
    @DisplayName("Có cấu hình khóa: token vẫn dùng được sau khi khởi động lại")
    void aConfiguredSecretSurvivesRestart() {
        String secret = "khoa-chi-dung-trong-test-dai-hon-32-ky-tu";
        String token = new JwtTokenProvider(secret, 60_000).generateToken("admin", "ROLE_ADMIN");

        assertThat(new JwtTokenProvider(secret, 60_000).getUsernameFromJwt(token)).isEqualTo("admin");
    }
}
