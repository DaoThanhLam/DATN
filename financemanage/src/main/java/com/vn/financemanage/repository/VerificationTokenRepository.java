package com.vn.financemanage.repository;

import com.vn.financemanage.entity.VerificationToken;
import com.vn.financemanage.entity.VerificationToken.Purpose;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.List;

public interface VerificationTokenRepository
        extends JpaRepository<VerificationToken, Long> {

    // Lấy OTP mới nhất chưa sử dụng theo user và mục đích
    Optional<VerificationToken>
    findTopByUser_IdAndPurposeAndUsedFalseOrderByIdDesc(
            Long userId,
            Purpose purpose
    );

    // Lấy tất cả OTP chưa sử dụng theo user và mục đích
    List<VerificationToken> findAllByUser_IdAndPurposeAndUsedFalse(
            Long userId,
            VerificationToken.Purpose purpose
    );

    // Lấy OTP chưa sử dụng theo user, mục đích và email mới
    Optional<VerificationToken>
    findTopByUser_IdAndPurposeAndTargetEmailAndUsedFalseOrderByIdDesc(
            Long userId,
            Purpose purpose,
            String targetEmail
    );
    // Lấy OTP mới nhất, kể cả OTP đã sử dụng
        Optional<VerificationToken>
        findTopByUser_IdAndPurposeOrderByIdDesc(
                Long userId,
                Purpose purpose
        );
}
