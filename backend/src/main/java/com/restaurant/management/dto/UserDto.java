package com.restaurant.management.dto;

import com.restaurant.management.entity.Role;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class UserDto {
    private Long id;
    private String username;
    private String fullName;
    private String phone;
    private String email;
    private Role role;
    private Boolean active;
    private LocalDateTime createdAt;
}
