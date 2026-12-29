package com.restaurant.management.config;

import com.jayway.jsonpath.JsonPath;
import com.restaurant.management.entity.Role;
import com.restaurant.management.entity.User;
import com.restaurant.management.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Signs in for real: a mocked user would skip the filter these tests are about. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AccountAccessTest {

    private static final String PASSWORD = "mat-khau-cu";

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private User waiter;

    @BeforeEach
    void setUp() {
        waiter = userRepository.saveAndFlush(User.builder().username("nv_thu").password(passwordEncoder.encode(PASSWORD))
                .fullName("NV Thử").role(Role.ROLE_STAFF).active(true).build());
    }

    @Test
    @DisplayName("Khóa tài khoản thì phiên đang mở mất quyền ngay")
    void lockedAccountLosesAccessAtOnce() throws Exception {
        String token = login(PASSWORD);
        expectStatus(token, 200);

        waiter.setActive(false);
        userRepository.saveAndFlush(waiter);
        expectStatus(token, 401);
    }

    @Test
    @DisplayName("Đổi mật khẩu thì phiên cũ hết hiệu lực, phiên mới dùng được")
    void newPasswordEndsOldSessions() throws Exception {
        String oldToken = login(PASSWORD);
        changePassword("mat-khau-moi");

        expectStatus(oldToken, 401);
        expectStatus(login("mat-khau-moi"), 200);
    }

    @Test
    @DisplayName("Khóa, đổi mật khẩu rồi mở khóa: phiên cũ không sống lại")
    void unlockingAfterAPasswordResetKeepsTheOldTokenDead() throws Exception {
        String token = login(PASSWORD);
        waiter.setActive(false);
        changePassword("mat-khau-moi");
        waiter.setActive(true);
        userRepository.saveAndFlush(waiter);

        expectStatus(token, 401);
    }

    @Test
    @DisplayName("Đổi vai trò áp dụng ngay cho phiên đang mở")
    void roleChangeAppliesToTheNextRequest() throws Exception {
        String token = login(PASSWORD);
        waiter.setRole(Role.ROLE_KITCHEN);
        userRepository.saveAndFlush(waiter);

        expectStatus(token, 403);
    }

    private void changePassword(String password) {
        waiter.setPassword(passwordEncoder.encode(password));
        userRepository.saveAndFlush(waiter);
    }

    private String login(String password) throws Exception {
        String body = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"nv_thu\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }

    private void expectStatus(String token, int expected) throws Exception {
        mockMvc.perform(get("/api/reservations").header("Authorization", "Bearer " + token))
                .andExpect(status().is(expected));
    }
}
