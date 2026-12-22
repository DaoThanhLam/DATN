package com.vn.financemanage.service;

import com.vn.financemanage.entity.User;
import com.vn.financemanage.entity.VerificationToken;
import com.vn.financemanage.entity.VerificationToken.Purpose;
import com.vn.financemanage.repository.UserRepository;
import com.vn.financemanage.repository.VerificationTokenRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;

@Service
public class PasswordResetService {

    private final UserRepository userRepository;
    private final VerificationTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final SecureRandom secureRandom = new SecureRandom();

    @Value("${app.password-reset.otp-expiration-minutes:15}")
    private long expirationMinutes;

    public PasswordResetService(
            UserRepository userRepository,
            VerificationTokenRepository tokenRepository,
            PasswordEncoder passwordEncoder,
            EmailService emailService
    ) {
        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
    }

    @Transactional
    public void sendOtp(String email) {
        String normalizedEmail = email.trim();

        User user = userRepository.findByEmail(normalizedEmail)
                .orElse(null);

        // Không tiết lộ email có tồn tại hay không ở giao diện.
        if (user == null) {
            return;
        }

        if (!"ACTIVE".equals(user.getStatus())) {
            return;
        }

        String otp = String.format(
                "%06d",
                secureRandom.nextInt(1_000_000)
        );

        VerificationToken token = new VerificationToken();
        token.setUser(user);
        token.setOtpCode(otp);
        token.setPurpose(Purpose.FORGOT_PASSWORD);
        token.setExpiresAt(
                LocalDateTime.now().plusMinutes(expirationMinutes)
        );
        token.setUsed(false);

        // Lưu OTP trước khi gửi email.
        tokenRepository.save(token);

        // Nếu gửi email lỗi, exception sẽ được chuyển lên controller.
        emailService.sendOtp(user.getEmail(), otp);
    }

    @Transactional(readOnly = true)
    public boolean verifyOtp(String email, String otp) {
        User user = userRepository.findByEmail(email.trim())
                .orElse(null);

        if (user == null || !"ACTIVE".equals(user.getStatus())) {
            return false;
        }

        VerificationToken token = tokenRepository
                .findTopByUser_IdAndPurposeAndUsedFalseOrderByIdDesc(
                        user.getId(),
                        Purpose.FORGOT_PASSWORD
                )
                .orElse(null);

        return token != null
                && token.getOtpCode().equals(otp.trim())
                && token.getExpiresAt().isAfter(LocalDateTime.now());
    }

    @Transactional
    public void resetPassword(
            String email,
            String otp,
            String newPassword
    ) {
        User user = userRepository.findByEmail(email.trim())
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Mã OTP không hợp lệ hoặc đã hết hạn."
                        )
                );

        VerificationToken token = tokenRepository
                .findTopByUser_IdAndPurposeAndUsedFalseOrderByIdDesc(
                        user.getId(),
                        Purpose.FORGOT_PASSWORD
                )
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Mã OTP không hợp lệ hoặc đã hết hạn."
                        )
                );

        if (!"ACTIVE".equals(user.getStatus())
                || !token.getOtpCode().equals(otp.trim())
                || !token.getExpiresAt().isAfter(LocalDateTime.now())) {
            throw new IllegalArgumentException(
                    "Mã OTP không hợp lệ hoặc đã hết hạn."
            );
        }

        if (newPassword == null || newPassword.length() < 6
                || newPassword.length() > 100) {
            throw new IllegalArgumentException(
                    "Mật khẩu phải có từ 6 đến 100 ký tự."
            );
        }

        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        // Không cho sử dụng lại OTP.
        token.setUsed(true);
        tokenRepository.save(token);
    }
}