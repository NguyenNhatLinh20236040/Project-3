package com.restaurant.management.controller;

import com.restaurant.management.dto.CreateUserRequest;
import com.restaurant.management.dto.PasswordRequest;
import com.restaurant.management.dto.UpdateUserRequest;
import com.restaurant.management.dto.UserDto;
import com.restaurant.management.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@Tag(name = "User Management", description = "Quản lý tài khoản nội bộ (Admin)")
public class UserController {

    private final UserService userService;

    @GetMapping
    @Operation(summary = "Danh sách tài khoản")
    public ResponseEntity<List<UserDto>> getAllUsers() {
        return ResponseEntity.ok(userService.getAllUsers());
    }

    @PostMapping
    @Operation(summary = "Tạo tài khoản")
    public ResponseEntity<UserDto> createUser(@Valid @RequestBody CreateUserRequest request) {
        return new ResponseEntity<>(userService.createUser(request), HttpStatus.CREATED);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Sửa thông tin và vai trò")
    public ResponseEntity<UserDto> updateUser(@PathVariable Long id, @Valid @RequestBody UpdateUserRequest request,
                                              Authentication authentication) {
        return ResponseEntity.ok(userService.updateUser(id, request, authentication.getName()));
    }

    @PatchMapping("/{id}/active")
    @Operation(summary = "Khóa hoặc mở khóa tài khoản", description = "Khóa thì phiên đang mở mất quyền ngay")
    public ResponseEntity<UserDto> setActive(@PathVariable Long id, @RequestParam boolean active,
                                             Authentication authentication) {
        return ResponseEntity.ok(userService.setActive(id, active, authentication.getName()));
    }

    @PutMapping("/{id}/password")
    @Operation(summary = "Đặt lại mật khẩu", description = "Mọi phiên cũ của tài khoản hết hiệu lực")
    public ResponseEntity<Void> resetPassword(@PathVariable Long id, @Valid @RequestBody PasswordRequest request) {
        userService.resetPassword(id, request.getPassword());
        return ResponseEntity.noContent().build();
    }
}
