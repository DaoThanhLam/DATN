package com.vn.financemanage.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public class VerifyEmailOtpRequest {

    @NotBlank(message = "Vui lòng nhập mã OTP")
    @Pattern(
        regexp = "^[0-9]{6}$",
        message = "Mã OTP phải gồm đúng 6 chữ số"
    )
    private String otp;

    public String getOtp() {
        return otp;
    }

    public void setOtp(String otp) {
        this.otp = otp;
    }
}