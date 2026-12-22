
package com.vn.financemanage.service;

import com.vn.financemanage.entity.User;
import com.vn.financemanage.entity.VerificationToken;
import com.vn.financemanage.repository.UserRepository;
import com.vn.financemanage.repository.VerificationTokenRepository;
import com.vn.financemanage.dto.ConfirmChangePasswordRequest;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ChangePasswordService {

    private final UserRepository userRepository;
    private final VerificationTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;

    private final SecureRandom secureRandom = new SecureRandom();

    @Value("${app.password-reset.otp-expiration-minutes:10}")
    private long otpExpirationMinutes;

    public ChangePasswordService(
            UserRepository userRepository,
            VerificationTokenRepository tokenRepository,
            PasswordEncoder passwordEncoder,
            EmailService emailService) {
        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
    }

    // Bước 1: Kiểm tra mật khẩu hiện tại và gửi OTP
    @Transactional
    public void sendChangePasswordOtp(
            String email,
            String currentPassword) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Không tìm thấy tài khoản"));

       if (!"ACTIVE".equals(user.getStatus())) {
            throw new IllegalArgumentException(
                    "Tài khoản không hoạt động");
        }

        if (!passwordEncoder.matches(
                currentPassword, user.getPassword())) {
            throw new IllegalArgumentException(
                    "Mật khẩu hiện tại không chính xác");
        }

        // Không cho gửi OTP nếu chưa có email
        if (user.getEmail() == null || user.getEmail().isBlank()) {
            throw new IllegalArgumentException(
                    "Tài khoản chưa có email để xác minh");
        }

        // Vô hiệu hóa OTP đổi mật khẩu cũ
        List<VerificationToken> oldTokens =
                tokenRepository.findAllByUser_IdAndPurposeAndUsedFalse(
                        user.getId(),
                        VerificationToken.Purpose.CHANGE_PASSWORD);

        for (VerificationToken token : oldTokens) {
            token.setUsed(true);
        }
        tokenRepository.saveAll(oldTokens);

        // Tạo OTP 6 chữ số
        String otp = String.format(
                "%06d", secureRandom.nextInt(1_000_000));

        VerificationToken token = new VerificationToken();
        token.setUser(user);
        token.setOtpCode(otp);
        token.setPurpose(
                VerificationToken.Purpose.CHANGE_PASSWORD);
        token.setExpiresAt(
                LocalDateTime.now().plusMinutes(
                        otpExpirationMinutes));
        token.setUsed(false);

        tokenRepository.save(token);

        // Gửi OTP đến email đăng ký
        emailService.sendOtp(user.getEmail(), otp);
    }

    // Bước 2: Xác minh OTP và lưu mật khẩu mới
    @Transactional
    public void confirmChangePassword(
            String email,
            ConfirmChangePasswordRequest request) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Không tìm thấy tài khoản"));

        if (!request.getNewPassword().equals(
                request.getConfirmPassword())) {
            throw new IllegalArgumentException(
                    "Mật khẩu mới và xác nhận mật khẩu không khớp");
        }

        if (passwordEncoder.matches(
                request.getNewPassword(), user.getPassword())) {
            throw new IllegalArgumentException(
                    "Mật khẩu mới phải khác mật khẩu hiện tại");
        }

        VerificationToken token =
                tokenRepository
                    .findTopByUser_IdAndPurposeAndUsedFalseOrderByIdDesc(
                        user.getId(),
                        VerificationToken.Purpose.CHANGE_PASSWORD)
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Bạn chưa yêu cầu OTP hoặc OTP không còn hợp lệ"));

        if (token.getExpiresAt() == null
                || !token.getExpiresAt().isAfter(
                        LocalDateTime.now())) {
            token.setUsed(true);
            tokenRepository.save(token);
            throw new IllegalArgumentException(
                    "Mã OTP đã hết hạn. Vui lòng yêu cầu mã mới");
        }

        if (!token.getOtpCode().equals(request.getOtp().trim())) {
            throw new IllegalArgumentException(
                    "Mã OTP không chính xác");
        }

        // Chỉ cập nhật mật khẩu sau khi OTP hợp lệ
        user.setPassword(
                passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);

        // OTP chỉ được sử dụng một lần
        token.setUsed(true);
        tokenRepository.save(token);
    }
}
