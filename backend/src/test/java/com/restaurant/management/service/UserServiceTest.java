package com.restaurant.management.service;

import com.restaurant.management.dto.*;
import com.restaurant.management.entity.Role;
import com.restaurant.management.exception.BadRequestException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class UserServiceTest {

    private static final String PASSWORD = "mat-khau-thu";

    @Autowired private UserService userService;
    @Autowired private AuthService authService;

    @Test
    @DisplayName("Tài khoản vừa tạo đăng nhập được với đúng vai trò")
    void createsAnAccountThatCanLogIn() {
        UserDto created = userService.createUser(account("bep_thu", Role.ROLE_KITCHEN));

        assertThat(created.getActive()).isTrue();
        assertThat(login("bep_thu", PASSWORD).getRole()).isEqualTo(Role.ROLE_KITCHEN);
        assertThat(userService.getAllUsers()).extracting(UserDto::getUsername).contains("bep_thu", "admin");
    }

    @Test
    @DisplayName("Tên đăng nhập trùng khác hoa thường hoặc khoảng trắng vẫn là trùng")
    void usernameIsUniqueIgnoringCaseAndSpaces() {
        userService.createUser(account("lan", Role.ROLE_STAFF));
        assertThatThrownBy(() -> userService.createUser(account(" Lan ", Role.ROLE_STAFF)))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("đã tồn tại");
    }

    @Test
    @DisplayName("Đăng nhập không phân biệt hoa thường và khoảng trắng đầu cuối")
    void loginIgnoresCaseAndSpaces() {
        userService.createUser(account("Lan", Role.ROLE_STAFF));
        assertThat(login("lan ", PASSWORD).getUsername()).isEqualTo("Lan");
    }

    @Test
    @DisplayName("Không tạo hay chuyển tài khoản nội bộ thành khách")
    void customerRoleIsRejected() {
        assertThatThrownBy(() -> userService.createUser(account("khach", Role.ROLE_CUSTOMER)))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("Vai trò");
        Long id = userService.createUser(account("lan", Role.ROLE_STAFF)).getId();
        assertThatThrownBy(() -> userService.updateUser(id, profile("Lan", Role.ROLE_CUSTOMER), "admin"))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("Vai trò");
    }

    @Test
    @DisplayName("Admin không tự khóa, không tự đổi vai trò, nhưng tự sửa họ tên được")
    void adminCannotLockOrDemoteThemself() {
        Long id = userService.createUser(account("sep", Role.ROLE_ADMIN)).getId();

        assertThatThrownBy(() -> userService.setActive(id, false, "sep")).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> userService.updateUser(id, profile("Sếp", Role.ROLE_STAFF), "sep"))
                .isInstanceOf(BadRequestException.class);
        assertThat(userService.updateUser(id, profile("Sếp Mới", Role.ROLE_ADMIN), "sep").getFullName()).isEqualTo("Sếp Mới");
        assertThat(userService.setActive(id, false, "admin").getActive()).isFalse();
    }

    @Test
    @DisplayName("Sửa thông tin mà không gửi vai trò thì giữ vai trò hiện tại; tạo mới thì bắt buộc có")
    void editingWithoutARoleKeepsTheCurrentOne() {
        Long id = userService.createUser(account("sep2", Role.ROLE_ADMIN)).getId();
        userService.updateUser(id, profile("Sếp Hai", Role.ROLE_STAFF), "admin");

        assertThat(userService.updateUser(id, profile("Sếp Hai Mới", null), "admin").getRole()).isEqualTo(Role.ROLE_STAFF);
        assertThatThrownBy(() -> userService.createUser(account("thieu", null))).isInstanceOf(BadRequestException.class);
    }

    @Test
    @DisplayName("Đặt lại mật khẩu thay hẳn mật khẩu cũ")
    void resettingThePasswordReplacesIt() {
        Long id = userService.createUser(account("lan", Role.ROLE_STAFF)).getId();
        userService.resetPassword(id, "mat-khau-moi");

        assertThatThrownBy(() -> login("lan", PASSWORD)).isInstanceOf(BadRequestException.class);
        assertThat(login("lan", "mat-khau-moi").getUsername()).isEqualTo("lan");
    }

    @Test
    @DisplayName("Mật khẩu quá 72 byte bị từ chối vì BCrypt bỏ phần sau")
    void passwordBeyondBcryptLimitIsRejected() {
        Long id = userService.createUser(account("lan", Role.ROLE_STAFF)).getId();
        assertThatThrownBy(() -> userService.resetPassword(id, "ế".repeat(25))).isInstanceOf(BadRequestException.class);
    }

    private AuthResponse login(String username, String password) {
        LoginRequest request = new LoginRequest();
        request.setUsername(username);
        request.setPassword(password);
        return authService.login(request);
    }

    private CreateUserRequest account(String username, Role role) {
        CreateUserRequest request = new CreateUserRequest();
        request.setUsername(username);
        request.setPassword(PASSWORD);
        request.setFullName("Người thử");
        request.setRole(role);
        return request;
    }

    private UpdateUserRequest profile(String fullName, Role role) {
        UpdateUserRequest request = new UpdateUserRequest();
        request.setFullName(fullName);
        request.setRole(role);
        return request;
    }
}
