package com.restaurant.management.config;

import com.restaurant.management.dto.AuthResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Needs a real server: MockMvc skips the /error forward that used to turn 403 into 401 and sign people out. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ForbiddenResponseTest {

    @Autowired private TestRestTemplate rest;

    @Test
    @DisplayName("Thiếu quyền là 403 kèm lời giải thích, chưa đăng nhập mới là 401")
    void missingPermissionIsNotASignOut() {
        String token = rest.postForObject("/api/auth/login", Map.of("username", "staff", "password", "123456"), AuthResponse.class).getToken();
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);

        ResponseEntity<String> denied = rest.exchange("/api/users", HttpMethod.GET, new HttpEntity<>(headers), String.class);
        assertThat(denied.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(denied.getBody()).contains("không có quyền");
        assertThat(rest.getForEntity("/api/users", String.class).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }
}
