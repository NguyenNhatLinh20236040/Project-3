package com.restaurant.management.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class CreateUserRequest extends UpdateUserRequest {
    @NotBlank(message = "Tên đăng nhập không được để trống")
    @Size(max = 50, message = "Tên đăng nhập tối đa 50 ký tự")
    private String username;

    @NotNull(message = "Mật khẩu không được để trống")
    @Size(min = PasswordRequest.MIN, max = PasswordRequest.MAX, message = PasswordRequest.LENGTH_MESSAGE)
    private String password;
}
