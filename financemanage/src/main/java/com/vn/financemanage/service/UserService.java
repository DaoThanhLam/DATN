package com.vn.financemanage.service;

import com.vn.financemanage.dto.RegisterRequest;
import com.vn.financemanage.dto.UpdateProfileRequest;
import com.vn.financemanage.entity.User;
import com.vn.financemanage.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.transaction.annotation.Transactional;
import com.vn.financemanage.entity.VerificationToken;
import com.vn.financemanage.repository.VerificationTokenRepository;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final VerificationTokenRepository verificationTokenRepository;
    private final EmailService emailService;
    private final SecureRandom secureRandom = new SecureRandom();

    // Lấy đường dẫn từ application.properties
    @Value("${app.upload.dir}")
    private String uploadDir;

    public UserService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            VerificationTokenRepository verificationTokenRepository,
            EmailService emailService
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.verificationTokenRepository = verificationTokenRepository;
        this.emailService = emailService;
    }

    @Transactional
        public void register(RegisterRequest request) {

        // Kiểm tra email đã tồn tại
        if (userRepository.existsByEmail(request.getEmail())) {
                throw new IllegalArgumentException(
                        "Email đã được đăng ký"
                );
        }

        // Kiểm tra mật khẩu xác nhận
        if (!request.getPassword().equals(request.getConfirmPassword())) {
                throw new IllegalArgumentException(
                        "Mật khẩu xác nhận không khớp"
                );
        }

        User user = new User();

        user.setDisplayName(request.getDisplayName());
        user.setEmail(request.getEmail());

        user.setPassword(
                passwordEncoder.encode(request.getPassword())
        );

        user.setGender(request.getGender());
        user.setPhone(request.getPhone());

        user.setRole("USER");

        // Tài khoản chưa được xác thực email
        user.setStatus("PENDING");

        // XỬ LÝ AVATAR
        MultipartFile avatarFile = request.getAvatar();

        if (avatarFile == null || avatarFile.isEmpty()) {

                user.setAvatar("default_avatar.png");

        } else {

                String contentType = avatarFile.getContentType();

                if (contentType == null
                        || !contentType.startsWith("image/")) {

                throw new IllegalArgumentException(
                        "Avatar phải là file hình ảnh"
                );
                }

                try {

                Path avatarDirectory = Paths.get(uploadDir);
                Files.createDirectories(avatarDirectory);

                String originalFilename = avatarFile.getOriginalFilename();
                String extension = "";

                if (originalFilename != null
                        && originalFilename.contains(".")) {

                        extension = originalFilename.substring(
                                originalFilename.lastIndexOf(".")
                        );
                }

                String newFilename = UUID.randomUUID() + extension;

                Path filePath = avatarDirectory.resolve(newFilename);

                avatarFile.transferTo(filePath.toFile());

                user.setAvatar(newFilename);

                } catch (IOException e) {

                throw new IllegalArgumentException(
                        "Không thể lưu ảnh đại diện",
                        e
                );
                }
        }

        // Lưu tài khoản với trạng thái PENDING
        User savedUser = userRepository.save(user);

        // Tạo OTP gồm 6 chữ số
        String otp = String.format(
                "%06d",
                secureRandom.nextInt(1_000_000)
        );

        // Tạo bản ghi OTP
        VerificationToken token = new VerificationToken();

        token.setUser(savedUser);
        token.setOtpCode(otp);
        token.setPurpose(VerificationToken.Purpose.REGISTER);
        token.setExpiresAt(LocalDateTime.now().plusMinutes(10));
        token.setUsed(false);

        verificationTokenRepository.save(token);

        // Gửi OTP đến email đăng ký
        emailService.sendRegistrationOtp(savedUser.getEmail(), otp);
        }

        @Transactional
        public void verifyRegistrationOtp(String email, String otp) {

        // Tìm tài khoản theo email
        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Không tìm thấy tài khoản"
                        )
                );

        // Kiểm tra trạng thái tài khoản
        if (!"PENDING".equals(user.getStatus())) {
                throw new IllegalArgumentException(
                        "Tài khoản này đã được xác thực hoặc không hợp lệ"
                );
        }

        // Tìm OTP đăng ký mới nhất chưa sử dụng
        VerificationToken token = verificationTokenRepository
                .findTopByUser_IdAndPurposeAndUsedFalseOrderByIdDesc(
                        user.getId(),
                        VerificationToken.Purpose.REGISTER
                )
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Không tìm thấy mã OTP. Vui lòng đăng ký lại."
                        )
                );

        // Kiểm tra OTP hết hạn
        if (token.getExpiresAt().isBefore(LocalDateTime.now())) {

                token.setUsed(true);
                verificationTokenRepository.save(token);

                throw new IllegalArgumentException(
                        "Mã OTP đã hết hạn. Vui lòng yêu cầu gửi lại mã mới."
                );
        }

        // Kiểm tra mã OTP
        if (!token.getOtpCode().equals(otp)) {
                throw new IllegalArgumentException(
                        "Mã OTP không chính xác"
                );
        }

        // Đánh dấu OTP đã sử dụng
        token.setUsed(true);
        verificationTokenRepository.save(token);

        // Kích hoạt tài khoản
        user.setStatus("ACTIVE");
        userRepository.save(user);
        }

    public User findByEmail(String email) {

        return userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Không tìm thấy tài khoản với email: "
                                        + email
                        )
                );
    }

    
        @Transactional
        public User updateProfile(
                String currentEmail,
                UpdateProfileRequest request,
                MultipartFile avatarFile) {

        User user = userRepository.findByEmail(currentEmail)
                .orElseThrow(() ->
                        new IllegalArgumentException("Không tìm thấy tài khoản"));

        String displayName = request.getDisplayName().trim();

        if (displayName.isEmpty()) {
                throw new IllegalArgumentException(
                        "Họ tên không được để trống");
        }

        // Chỉ cập nhật thông tin cá nhân, không cập nhật email
        user.setDisplayName(displayName);
        user.setGender(request.getGender());
        user.setPhone(
                request.getPhone() == null
                        ? null
                        : request.getPhone().trim()
        );

        // Chỉ cập nhật avatar nếu người dùng chọn ảnh mới
        if (avatarFile != null && !avatarFile.isEmpty()) {

                String contentType = avatarFile.getContentType();

                if (contentType == null ||
                        !java.util.Set.of(
                                "image/jpeg",
                                "image/png",
                                "image/webp"
                        ).contains(contentType)) {
                throw new IllegalArgumentException(
                        "Avatar chỉ chấp nhận ảnh JPG, PNG hoặc WEBP");
                }

                if (avatarFile.getSize() > 5 * 1024 * 1024) {
                throw new IllegalArgumentException(
                        "Ảnh đại diện không được vượt quá 5 MB");
                }

                try {
                Path avatarDirectory = Paths.get(uploadDir);
                Files.createDirectories(avatarDirectory);

                String originalFilename = avatarFile.getOriginalFilename();
                String extension = ".jpg";

                if (originalFilename != null &&
                        originalFilename.lastIndexOf('.') >= 0) {
                        extension = originalFilename.substring(
                                originalFilename.lastIndexOf('.')
                        ).toLowerCase(java.util.Locale.ROOT);
                }

                if (!java.util.Set.of(".jpg", ".jpeg", ".png", ".webp")
                        .contains(extension)) {
                        throw new IllegalArgumentException(
                                "Định dạng ảnh không hợp lệ");
                }

                String newFilename = UUID.randomUUID() + extension;
                Path filePath = avatarDirectory.resolve(newFilename).normalize();

                if (!filePath.startsWith(
                        avatarDirectory.toAbsolutePath().normalize())
                        && avatarDirectory.isAbsolute()) {
                        throw new IllegalArgumentException(
                                "Đường dẫn ảnh không hợp lệ");
                }

                avatarFile.transferTo(filePath.toFile());

                user.setAvatar(newFilename);

                } catch (IOException e) {
                throw new IllegalArgumentException(
                        "Không thể lưu ảnh đại diện", e);
                }
        }

        return userRepository.save(user);
        }

    

}