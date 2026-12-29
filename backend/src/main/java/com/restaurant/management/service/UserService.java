package com.restaurant.management.service;

import com.restaurant.management.dto.CreateUserRequest;
import com.restaurant.management.dto.UpdateUserRequest;
import com.restaurant.management.dto.UserDto;
import com.restaurant.management.entity.Role;
import com.restaurant.management.entity.User;
import com.restaurant.management.exception.BadRequestException;
import com.restaurant.management.exception.ResourceNotFoundException;
import com.restaurant.management.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.List;

/** Accounts are locked, never deleted: order history refers to people by username. */
@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public List<UserDto> getAllUsers() {
        return userRepository.findAll(Sort.by("fullName")).stream().map(this::toDto).toList();
    }

    @Transactional
    public UserDto createUser(CreateUserRequest request) {
        String username = request.getUsername().trim();
        if (userRepository.existsByUsernameIgnoreCase(username)) {
            throw new BadRequestException("Tên đăng nhập đã tồn tại");
        }
        User user = User.builder().username(username).password(encode(request.getPassword())).build();
        applyProfile(user, request);
        return toDto(userRepository.save(user));
    }

    @Transactional
    public UserDto updateUser(Long id, UpdateUserRequest request, String actor) {
        User user = findUser(id);
        if (user.getUsername().equals(actor) && request.getRole() != null && user.getRole() != request.getRole()) {
            throw new BadRequestException("Không thể tự đổi vai trò của mình");
        }
        applyProfile(user, request);
        return toDto(userRepository.save(user));
    }

    @Transactional
    public UserDto setActive(Long id, boolean active, String actor) {
        User user = findUser(id);
        if (user.getUsername().equals(actor) && !active) {
            throw new BadRequestException("Không thể tự khóa tài khoản của mình");
        }
        user.setActive(active);
        return toDto(userRepository.save(user));
    }

    @Transactional
    public void resetPassword(Long id, String password) {
        User user = findUser(id);
        user.setPassword(encode(password));
        userRepository.save(user);
    }

    private void applyProfile(User user, UpdateUserRequest request) {
        Role role = request.getRole() != null ? request.getRole() : user.getRole();
        if (role == null || request.getRole() == Role.ROLE_CUSTOMER) {
            throw new BadRequestException("Vai trò phải là Quản lý, Nhân viên hoặc Bếp");
        }
        user.setFullName(request.getFullName().trim());
        user.setPhone(request.getPhone());
        user.setEmail(request.getEmail());
        user.setRole(role);
    }

    private String encode(String password) {
        // BCrypt ignores everything after 72 bytes, and accented letters take 2-3 bytes each
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BadRequestException("Mật khẩu quá dài, hãy bớt ký tự có dấu");
        }
        return passwordEncoder.encode(password);
    }

    private User findUser(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản với ID: " + id));
    }

    private UserDto toDto(User user) {
        return UserDto.builder()
                .id(user.getId())
                .username(user.getUsername())
                .fullName(user.getFullName())
                .phone(user.getPhone())
                .email(user.getEmail())
                .role(user.getRole())
                .active(user.getActive())
                .createdAt(user.getCreatedAt())
                .build();
    }
}
