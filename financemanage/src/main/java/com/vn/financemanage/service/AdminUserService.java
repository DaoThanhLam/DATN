
package com.vn.financemanage.service;

import com.vn.financemanage.entity.User;
import com.vn.financemanage.repository.UserRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class AdminUserService {

    private static final String DEFAULT_AVATAR = "default_avatar.png";
    private static final long MAX_AVATAR_SIZE = 5 * 1024 * 1024;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TransactionTemplate transactionTemplate;

    @Value("${app.upload.dir}")
    private String uploadDir;

    public AdminUserService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            PlatformTransactionManager transactionManager) {

        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;

        this.transactionTemplate =
                new TransactionTemplate(transactionManager);
    }

    // =========================
    // TÌM KIẾM VÀ LỌC TÀI KHOẢN
    // =========================

    public List<User> searchUsers(
            String keyword,
            String role,
            String status) {

        keyword = normalize(keyword);
        role = normalize(role);
        status = normalize(status);

        return userRepository.searchUsers(
                keyword,
                role,
                status
        );
    }

    // =========================
    // LẤY TÀI KHOẢN THEO ID
    // =========================

    public User getUserById(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Không tìm thấy tài khoản."
                        ));
    }

    // =========================
    // LẤY TÀI KHOẢN THEO EMAIL
    // =========================

    public User getUserByEmail(String email) {
        String normalizedEmail = validateEmail(email);

        return userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Không tìm thấy tài khoản."
                        ));
    }

    // =========================
    // TẠO TÀI KHOẢN
    // =========================

    public void createUser(
            String displayName,
            String email,
            String password,
            String gender,
            String phone,
            String role,
            String status,
            MultipartFile avatarFile) {

        displayName = validateDisplayName(displayName);
        email = validateEmail(email);
        password = validatePassword(password);
        gender = normalize(gender);
        phone = normalize(phone);
        role = validateRole(role);
        status = validateStatus(status);

        if (userRepository.existsByEmail(email)) {
            throw new IllegalArgumentException(
                    "Email đã được đăng ký."
            );
        }

        User user = new User();

        user.setDisplayName(displayName);
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(password));
        user.setGender(gender);
        user.setPhone(phone);
        user.setRole(role);
        user.setStatus(status);

        // Không chọn ảnh thì sử dụng avatar mặc định.
        String avatarName = saveAvatar(avatarFile);
        user.setAvatar(avatarName);

        try {
            userRepository.saveAndFlush(user);
        } catch (RuntimeException ex) {
            deleteUploadedAvatar(avatarName);
            throw ex;
        }
    }

    // =========================
    // CẬP NHẬT TÀI KHOẢN
    // =========================

    public void updateUser(
            Long id,
            String displayName,
            String email,
            String gender,
            String phone,
            String role,
            String status,
            MultipartFile avatarFile) {

        User user = getUserById(id);

        displayName = validateDisplayName(displayName);
        email = validateEmail(email);
        gender = normalize(gender);
        phone = normalize(phone);
        role = validateRole(role);
        status = validateStatus(status);

        userRepository.findByEmail(email)
                .filter(existing ->
                        !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new IllegalArgumentException(
                            "Email đã được tài khoản khác sử dụng."
                    );
                });

        String oldAvatar = user.getAvatar();
        String newAvatar = oldAvatar;

        // Chỉ thay avatar khi người quản trị chọn ảnh mới.
        if (avatarFile != null && !avatarFile.isEmpty()) {
            newAvatar = saveAvatar(avatarFile);
        }

        user.setDisplayName(displayName);
        user.setEmail(email);
        user.setGender(gender);
        user.setPhone(phone);
        user.setRole(role);
        user.setStatus(status);
        user.setAvatar(newAvatar);

        try {
            userRepository.saveAndFlush(user);
        } catch (RuntimeException ex) {
            if (!sameAvatar(oldAvatar, newAvatar)) {
                deleteUploadedAvatar(newAvatar);
            }
            throw ex;
        }

        // Chỉ xóa ảnh cũ sau khi cập nhật database thành công.
        if (!sameAvatar(oldAvatar, newAvatar)) {
            deleteUploadedAvatar(oldAvatar);
        }
    }

    // =========================
    // KHÓA TÀI KHOẢN
    // =========================

    public void lockUser(Long id, String currentUserEmail) {

        User user = getUserById(id);

        // Không cho khóa tài khoản đang đăng nhập
        if (currentUserEmail != null
                && currentUserEmail.equalsIgnoreCase(user.getEmail())) {
            throw new IllegalArgumentException(
                    "Bạn không thể khóa tài khoản đang đăng nhập."
            );
        }

        // Không cho khóa tài khoản ADMIN
        if ("ADMIN".equalsIgnoreCase(user.getRole())) {
            throw new IllegalArgumentException(
                    "Không thể khóa tài khoản ADMIN."
            );
        }

        if ("LOCKED".equalsIgnoreCase(user.getStatus())) {
            throw new IllegalArgumentException(
                    "Tài khoản này đã bị khóa."
            );
        }

        if ("INACTIVE".equalsIgnoreCase(user.getStatus())) {
            throw new IllegalArgumentException(
                    "Không thể khóa tài khoản đã ngừng hoạt động."
            );
        }

        user.setStatus("LOCKED");
        userRepository.save(user);
    }

    // =========================
    // MỞ KHÓA TÀI KHOẢN
    // =========================

    public void unlockUser(Long id) {

        User user = getUserById(id);

        if ("ADMIN".equalsIgnoreCase(user.getRole())) {
            throw new IllegalArgumentException(
                    "Không thể thay đổi trạng thái tài khoản ADMIN."
            );
        }

        if (!"LOCKED".equalsIgnoreCase(user.getStatus())) {
            throw new IllegalArgumentException(
                    "Tài khoản này hiện không ở trạng thái bị khóa."
            );
        }

        user.setStatus("ACTIVE");
        userRepository.save(user);
    }

    // =========================
    // XÓA TÀI KHOẢN
    // =========================

   
    public String deleteUser(Long id, String currentUserEmail) {

        User user = getUserById(id);

        // Không cho xóa tài khoản đang đăng nhập
        if (currentUserEmail != null
                && currentUserEmail.equalsIgnoreCase(user.getEmail())) {
            throw new IllegalArgumentException(
                    "Bạn không thể xóa tài khoản đang đăng nhập."
            );
        }

        // Không cho xóa tài khoản ADMIN
        if ("ADMIN".equalsIgnoreCase(user.getRole())) {
            throw new IllegalArgumentException(
                    "Không thể xóa tài khoản ADMIN."
            );
        }

        String avatarName = user.getAvatar();

        try {
            transactionTemplate.setPropagationBehavior(
                    TransactionDefinition.PROPAGATION_REQUIRES_NEW
            );

            transactionTemplate.executeWithoutResult(transactionStatus -> {
                userRepository.delete(user);
                userRepository.flush();
            });

            deleteUploadedAvatar(avatarName);
            return "DELETED";

        } catch (DataIntegrityViolationException ex) {
            // Nếu tài khoản có dữ liệu liên quan thì chuyển sang INACTIVE
            transactionTemplate.executeWithoutResult(transactionStatus -> {
                User existingUser = getUserById(id);
                existingUser.setStatus("INACTIVE");
                userRepository.saveAndFlush(existingUser);
            });

            return "DEACTIVATED";
        }
    }


    // =========================
    // LƯU AVATAR
    // =========================

    private String saveAvatar(MultipartFile avatarFile) {

        if (avatarFile == null || avatarFile.isEmpty()) {
            return DEFAULT_AVATAR;
        }

        if (avatarFile.getSize() > MAX_AVATAR_SIZE) {
            throw new IllegalArgumentException(
                    "Ảnh đại diện không được vượt quá 5 MB."
            );
        }

        String contentType = avatarFile.getContentType();

        if (contentType == null
                || !contentType.matches(
                        "(?i)^image/(jpeg|png|gif|webp)$")) {
            throw new IllegalArgumentException(
                    "Avatar chỉ chấp nhận file JPG, PNG, GIF hoặc WEBP."
            );
        }

        String extension;

        switch (contentType.toLowerCase(Locale.ROOT)) {
            case "image/jpeg":
                extension = ".jpg";
                break;
            case "image/png":
                extension = ".png";
                break;
            case "image/gif":
                extension = ".gif";
                break;
            case "image/webp":
                extension = ".webp";
                break;
            default:
                throw new IllegalArgumentException(
                        "Định dạng ảnh không được hỗ trợ."
                );
        }

        String fileName = UUID.randomUUID() + extension;

        Path directory = Paths.get(uploadDir)
                .toAbsolutePath()
                .normalize();

        Path destination = directory.resolve(fileName)
                .normalize();

        if (!destination.startsWith(directory)) {
            throw new IllegalArgumentException(
                    "Đường dẫn avatar không hợp lệ."
            );
        }

        try {
            Files.createDirectories(directory);
            avatarFile.transferTo(destination.toFile());
            return fileName;

        } catch (IOException ex) {
            throw new IllegalStateException(
                    "Không thể lưu ảnh đại diện.",
                    ex
            );
        }
    }

    // =========================
    // XÓA FILE AVATAR
    // =========================

    private void deleteUploadedAvatar(String fileName) {

        if (fileName == null
                || fileName.trim().isEmpty()
                || DEFAULT_AVATAR.equals(fileName)) {
            return;
        }

        try {
            Path directory = Paths.get(uploadDir)
                    .toAbsolutePath()
                    .normalize();

            Path file = directory.resolve(fileName)
                    .normalize();

            // Không cho phép xóa file bên ngoài thư mục avatar.
            if (file.startsWith(directory)) {
                Files.deleteIfExists(file);
            }

        } catch (IOException ex) {
            // Không làm gián đoạn thao tác tài khoản nếu xóa file lỗi.
        }
    }

    private boolean sameAvatar(String first, String second) {
        if (first == null) {
            return second == null;
        }
        return first.equals(second);
    }

    // =========================
    // KIỂM TRA DỮ LIỆU
    // =========================

    private String validateDisplayName(String displayName) {
        displayName = normalize(displayName);

        if (displayName == null) {
            throw new IllegalArgumentException(
                    "Tên hiển thị không được để trống."
            );
        }

        if (displayName.length() > 100) {
            throw new IllegalArgumentException(
                    "Tên hiển thị không được vượt quá 100 ký tự."
            );
        }

        return displayName;
    }

    private String validateEmail(String email) {
        email = normalize(email);

        if (email == null
                || !email.matches(
                        "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")) {
            throw new IllegalArgumentException(
                    "Email không hợp lệ."
            );
        }

        return email;
    }

    private String validatePassword(String password) {
        if (password == null
                || password.trim().length() < 6
                || password.length() > 100) {
            throw new IllegalArgumentException(
                    "Mật khẩu phải có từ 6 đến 100 ký tự."
            );
        }

        return password;
    }

    private String validateRole(String role) {
        role = normalize(role);

        if (role == null
                || (!"USER".equalsIgnoreCase(role)
                && !"ADMIN".equalsIgnoreCase(role))) {
            throw new IllegalArgumentException(
                    "Vai trò không hợp lệ."
            );
        }

        return role.toUpperCase(Locale.ROOT);
    }

    private String validateStatus(String status) {
        status = normalize(status);

        if (status == null
                || (!"ACTIVE".equalsIgnoreCase(status)
                && !"INACTIVE".equalsIgnoreCase(status)
                && !"LOCKED".equalsIgnoreCase(status))) {
            throw new IllegalArgumentException(
                    "Trạng thái tài khoản không hợp lệ."
            );
        }

        return status.toUpperCase(Locale.ROOT);
    }

    private String normalize(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }

        return value.trim();
    }
}
