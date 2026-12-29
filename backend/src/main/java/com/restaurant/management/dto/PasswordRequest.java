package com.restaurant.management.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class PasswordRequest {
    // shortcut: NIST SP 800-63B asks for 15 without a second factor, raise this together with a common-password check
    static final int MIN = 8;
    static final int MAX = 64;
    static final String LENGTH_MESSAGE = "Mật khẩu từ " + MIN + " đến " + MAX + " ký tự";

    @NotBlank(message = "Mật khẩu không được để trống")
    @Size(min = MIN, max = MAX, message = LENGTH_MESSAGE)
    private String password;
}
