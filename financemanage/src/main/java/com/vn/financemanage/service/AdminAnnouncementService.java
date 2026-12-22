package com.vn.financemanage.service;

import com.vn.financemanage.entity.AdminAnnouncement;
import com.vn.financemanage.entity.User;
import com.vn.financemanage.repository.AdminAnnouncementRepository;
import com.vn.financemanage.repository.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AdminAnnouncementService {

    private final AdminAnnouncementRepository announcementRepository;
    private final UserRepository userRepository;

    public AdminAnnouncementService(
            AdminAnnouncementRepository announcementRepository,
            UserRepository userRepository) {
        this.announcementRepository = announcementRepository;
        this.userRepository = userRepository;
    }

    // Lấy tất cả thông báo
    @Transactional(readOnly = true)
    public List<AdminAnnouncement> getAllAnnouncements() {
        return announcementRepository.findAllByOrderByCreatedAtDesc();
    }

    // Tìm kiếm thông báo theo tiêu đề
    @Transactional(readOnly = true)
    public List<AdminAnnouncement> searchAnnouncements(String keyword) {

        if (keyword == null || keyword.trim().isEmpty()) {
            return getAllAnnouncements();
        }

        return announcementRepository
                .findByTitleContainingIgnoreCaseOrderByCreatedAtDesc(
                        keyword.trim()
                );
    }

    // Thêm thông báo
    @Transactional
    public AdminAnnouncement createAnnouncement(
            String title,
            String message,
            AdminAnnouncement.Type type,
            String adminEmail) {

        User admin = userRepository.findByEmail(adminEmail)
                .orElseThrow(() ->
                        new IllegalArgumentException("Không tìm thấy Admin"));

        if (!"ADMIN".equals(admin.getRole())) {
            throw new IllegalArgumentException(
                    "Bạn không có quyền tạo thông báo");
        }

        AdminAnnouncement announcement = new AdminAnnouncement();

        announcement.setTitle(title.trim());
        announcement.setMessage(message.trim());
        announcement.setType(type);
        announcement.setCreatedBy(admin);

        return announcementRepository.save(announcement);
    }

    // Cập nhật thông báo
    @Transactional
    public AdminAnnouncement updateAnnouncement(
            Long id,
            String title,
            String message,
            AdminAnnouncement.Type type) {

        AdminAnnouncement announcement = announcementRepository
                .findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Không tìm thấy thông báo"));

        announcement.setTitle(title.trim());
        announcement.setMessage(message.trim());
        announcement.setType(type);

        return announcementRepository.save(announcement);
    }

    // Xóa thông báo
    @Transactional
    public void deleteAnnouncement(Long id) {

        AdminAnnouncement announcement = announcementRepository
                .findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Không tìm thấy thông báo"));

        announcementRepository.delete(announcement);
    }
    // Lấy thông báo theo ID
    @Transactional(readOnly = true)
    public AdminAnnouncement getAnnouncementById(Long id) {

        return announcementRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Không tìm thấy thông báo"));
    }
}
