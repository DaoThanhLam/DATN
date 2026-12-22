package com.vn.financemanage.dto;

import jakarta.validation.constraints.NotBlank;

public class ChangePasswordRequest {
     @NotBlank(message = "Vui lòng nhập mật khẩu hiện tại")
    private String currentPassword;

    public String getCurrentPassword() {
        return currentPassword;
    }

    public void setCurrentPassword(String currentPassword) {
        this.currentPassword = currentPassword;
    }
}
