package com.vn.financemanage.repository;

import com.vn.financemanage.entity.AdminAnnouncement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;


public interface AdminAnnouncementRepository
        extends JpaRepository<AdminAnnouncement, Long> {

    // Lấy tất cả thông báo, mới nhất trước
    List<AdminAnnouncement> findAllByOrderByCreatedAtDesc();

    // Tìm kiếm thông báo theo tiêu đề
    List<AdminAnnouncement> findByTitleContainingIgnoreCaseOrderByCreatedAtDesc(
            String title
    );
    List<AdminAnnouncement> findTop5ByOrderByCreatedAtDesc();
}
