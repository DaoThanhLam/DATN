package com.vn.financemanage.service;

import com.vn.financemanage.dto.ChangeEmailRequest;
import com.vn.financemanage.dto.VerifyEmailOtpRequest;
import com.vn.financemanage.entity.User;
import com.vn.financemanage.entity.VerificationToken;
import com.vn.financemanage.repository.UserRepository;
import com.vn.financemanage.repository.VerificationTokenRepository;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EmailVerificationService {

    private final UserRepository userRepository;
    private final VerificationTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;

    private final SecureRandom secureRandom = new SecureRandom();

    @Value("${app.email-change.otp-expiration-minutes:5}")
    private long otpExpirationMinutes;

    @Value("${app.email-change.resend-cooldown-seconds:60}")
    private long resendCooldownSeconds;

    public EmailVerificationService(
            UserRepository userRepository,
            VerificationTokenRepository tokenRepository,
            PasswordEncoder passwordEncoder,
            EmailService emailService) {

        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
    }

    // BƯỚC 1: Yêu cầu thay đổi email và gửi OTP
    @Transactional
    public void requestEmailChange(
            String currentEmail,
            ChangeEmailRequest request) {

        User user = getActiveUser(currentEmail);

        // Kiểm tra mật khẩu hiện tại
        if (!passwordEncoder.matches(
                request.getCurrentPassword(),
                user.getPassword())) {

            throw new IllegalArgumentException(
                    "Mật khẩu hiện tại không chính xác");
        }

        String newEmail = request.getNewEmail()
                .trim()
                .toLowerCase(Locale.ROOT);

        // Không cho đổi sang email hiện tại
        if (newEmail.equalsIgnoreCase(user.getEmail())) {
            throw new IllegalArgumentException(
                    "Email mới phải khác email hiện tại");
        }

        // Kiểm tra email đã được tài khoản khác sử dụng
        if (userRepository.findByEmail(newEmail).isPresent()) {
            throw new IllegalArgumentException(
                    "Email này đã được sử dụng");
        }

        // Kiểm tra thời gian gửi OTP gần nhất
        checkResendCooldown(user);

        // Lưu email đang chờ xác thực
        user.setPendingEmail(newEmail);
        userRepository.save(user);

        // Tạo và gửi OTP
        createAndSendOtp(user, newEmail);
    }

    // BƯỚC 2: Gửi lại OTP
    @Transactional
    public void resendEmailChangeOtp(String currentEmail) {

        User user = getActiveUser(currentEmail);

        String pendingEmail = user.getPendingEmail();

        if (pendingEmail == null || pendingEmail.isBlank()) {
            throw new IllegalArgumentException(
                    "Bạn chưa có yêu cầu thay đổi email");
        }

        if (userRepository.findByEmail(pendingEmail).isPresent()) {
            throw new IllegalArgumentException(
                    "Email này đã được tài khoản khác sử dụng");
        }

        checkResendCooldown(user);

        createAndSendOtp(user, pendingEmail);
    }

    // BƯỚC 3: Xác thực OTP và cập nhật email
    @Transactional(noRollbackFor = IllegalArgumentException.class)
    public void verifyEmailChangeOtp(
            String currentEmail,
            VerifyEmailOtpRequest request) {

        User user = getActiveUser(currentEmail);

        String pendingEmail = user.getPendingEmail();

        if (pendingEmail == null || pendingEmail.isBlank()) {
            throw new IllegalArgumentException(
                    "Bạn chưa yêu cầu thay đổi email");
        }

        VerificationToken token = tokenRepository
                .findTopByUser_IdAndPurposeAndTargetEmailAndUsedFalseOrderByIdDesc(
                        user.getId(),
                        VerificationToken.Purpose.CHANGE_EMAIL,
                        pendingEmail)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Không tìm thấy OTP hợp lệ. Vui lòng yêu cầu mã mới"));

        // Kiểm tra thời hạn OTP
        if (token.getExpiresAt() == null
                || !token.getExpiresAt().isAfter(LocalDateTime.now())) {

            token.setUsed(true);
            tokenRepository.save(token);

            user.setPendingEmail(null);
            userRepository.save(user);

            throw new IllegalArgumentException(
                    "Mã OTP đã hết hạn. Vui lòng yêu cầu mã mới");
        }

        // Kiểm tra số lần nhập sai
        if (token.getAttempts() >= 5) {
            token.setUsed(true);
            tokenRepository.save(token);

            throw new IllegalArgumentException(
                    "Bạn đã nhập sai OTP quá 5 lần. Vui lòng yêu cầu mã mới");
        }

        String inputOtp = request.getOtp().trim();

        // Kiểm tra OTP
        if (!token.getOtpCode().equals(inputOtp)) {

            int attempts = token.getAttempts() + 1;
            token.setAttempts(attempts);

            if (attempts >= 5) {
                token.setUsed(true);
                user.setPendingEmail(null);
                userRepository.save(user);

                tokenRepository.save(token);

                throw new IllegalArgumentException(
                        "Bạn đã nhập sai OTP 5 lần. Vui lòng yêu cầu mã mới");
            }

            tokenRepository.save(token);

            throw new IllegalArgumentException(
                    "Mã OTP không chính xác. Bạn còn "
                    + (5 - attempts) + " lần thử");
        }

        // Kiểm tra email lần cuối trước khi cập nhật
        if (userRepository.findByEmail(pendingEmail).isPresent()) {
            token.setUsed(true);
            tokenRepository.save(token);

            user.setPendingEmail(null);
            userRepository.save(user);

            throw new IllegalArgumentException(
                    "Email này đã được tài khoản khác sử dụng");
        }

        // OTP hợp lệ: cập nhật email chính thức
        user.setEmail(pendingEmail);
        user.setPendingEmail(null);

        userRepository.save(user);

        // OTP chỉ được sử dụng một lần
        token.setUsed(true);
        tokenRepository.save(token);
    }

    // Tìm tài khoản đang hoạt động
    private User getActiveUser(String email) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Không tìm thấy tài khoản"));

        if (!"ACTIVE".equals(user.getStatus())) {
            throw new IllegalArgumentException(
                    "Tài khoản không hoạt động");
        }

        return user;
    }

    // Kiểm tra thời gian chờ gửi lại OTP
    private void checkResendCooldown(User user) {

        tokenRepository
                .findTopByUser_IdAndPurposeOrderByIdDesc(
                        user.getId(),
                        VerificationToken.Purpose.CHANGE_EMAIL)
                .ifPresent(token -> {

                    if (token.getCreatedAt() != null) {

                        LocalDateTime allowedTime =
                                token.getCreatedAt().plusSeconds(
                                        resendCooldownSeconds);

                        if (LocalDateTime.now().isBefore(allowedTime)) {
                            throw new IllegalArgumentException(
                                    "Vui lòng chờ "
                                    + resendCooldownSeconds
                                    + " giây giữa các lần gửi OTP");
                        }
                    }
                });
    }

    // Tạo OTP và gửi đến email mới
    private void createAndSendOtp(
            User user,
            String targetEmail) {

        // Vô hiệu hóa các OTP đổi email cũ
        List<VerificationToken> oldTokens =
                tokenRepository
                    .findAllByUser_IdAndPurposeAndUsedFalse(
                        user.getId(),
                        VerificationToken.Purpose.CHANGE_EMAIL);

        for (VerificationToken oldToken : oldTokens) {
            oldToken.setUsed(true);
        }

        tokenRepository.saveAll(oldTokens);

        // Sinh OTP 6 chữ số
        String otp = String.format(
                "%06d",
                secureRandom.nextInt(1_000_000));

        VerificationToken token = new VerificationToken();

        token.setUser(user);
        token.setOtpCode(otp);
        token.setTargetEmail(targetEmail);
        token.setPurpose(
                VerificationToken.Purpose.CHANGE_EMAIL);
        token.setExpiresAt(
                LocalDateTime.now().plusMinutes(
                        otpExpirationMinutes));
        token.setAttempts(0);
        token.setUsed(false);

        tokenRepository.save(token);

        // Gửi OTP đến email mới
        emailService.sendChangeEmailOtp(targetEmail, otp);
    }
}
