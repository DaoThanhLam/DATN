
package com.vn.financemanage.service;

import com.vn.financemanage.entity.User;
import com.vn.financemanage.entity.Wallet;
import com.vn.financemanage.repository.WalletRepository;
import com.vn.financemanage.repository.TransactionRepository;
import com.vn.financemanage.repository.DebtRepository;
import com.vn.financemanage.repository.DebtPaymentRepository;
import com.vn.financemanage.repository.SavingGoalContributionRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class WalletService {

    private final WalletRepository walletRepository;
    private final TransactionRepository transactionRepository;
    private final DebtRepository debtRepository;
    private final DebtPaymentRepository debtPaymentRepository;
    private final SavingGoalContributionRepository contributionRepository;

    public WalletService(
            WalletRepository walletRepository,
            TransactionRepository transactionRepository,
            DebtRepository debtRepository,
            DebtPaymentRepository debtPaymentRepository,
            SavingGoalContributionRepository contributionRepository
    ) {
        this.walletRepository = walletRepository;
        this.transactionRepository = transactionRepository;
        this.debtRepository = debtRepository;
        this.debtPaymentRepository = debtPaymentRepository;
        this.contributionRepository = contributionRepository;
    }

    public boolean hasOtherPrimaryWallet(User user, Long walletId) {
        return walletRepository
                .existsByUserAndIsPrimaryTrueAndIdNot(user, walletId);
    }

    public List<Wallet> getUserWallets(User user) {
        return walletRepository.findByUserOrderByCreatedAtDesc(user);
    }

    public boolean hasPrimaryWallet(User user) {
        return walletRepository.existsByUserAndIsPrimaryTrue(user);
    }

    public Wallet getWallet(Long id, User user) {
        return walletRepository.findByIdAndUser(id, user)
                .orElseThrow(() ->
                        new IllegalArgumentException("Không tìm thấy ví"));
    }

    public BigDecimal getTotalBalance(User user) {
        return getUserWallets(user).stream()
                .map(Wallet::getBalance)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public void createWallet(
            User user,
            String name,
            String type,
            BigDecimal balance,
            String description,
            boolean isPrimary
    ) {
        validateWallet(name, type, balance, description);

        Wallet wallet = new Wallet();
        wallet.setUser(user);
        wallet.setName(name.trim());
        wallet.setType(type);

        if (isPrimary) {
            if (hasPrimaryWallet(user)) {
                throw new IllegalArgumentException(
                        "Bạn đã có ví chính. Mỗi người chỉ được có một ví chính.");
            }
            wallet.setPrimary(true);
        } else {
            wallet.setPrimary(false);
        }

        wallet.setBalance(balance == null ? BigDecimal.ZERO : balance);
        wallet.setDescription(
                description == null ? null : description.trim());

        walletRepository.save(wallet);
    }

    @Transactional
    public void updateWallet(
            Long id,
            User user,
            String name,
            String type,
            BigDecimal balance,
            String description,
            boolean isPrimary
    ) {
        Wallet wallet = getWallet(id, user);

        validateWallet(name, type, balance, description);

        if (isPrimary) {
            if (hasOtherPrimaryWallet(user, id)) {
                throw new IllegalArgumentException(
                        "Bạn đã có ví chính khác. Mỗi người chỉ được có một ví chính.");
            }
            wallet.setPrimary(true);
        } else {
            wallet.setPrimary(false);
        }

        wallet.setName(name.trim());
        wallet.setType(type);
        wallet.setBalance(balance == null ? BigDecimal.ZERO : balance);
        wallet.setDescription(
                description == null ? null : description.trim());

        walletRepository.save(wallet);
    }

    // =========================
    // DELETE
    // =========================

    @Transactional
    public void deleteWallet(Long id, User user) {

        Wallet wallet = getWallet(id, user);

        // 1. Kiểm tra giao dịch
        if (transactionRepository.existsByWallet_Id(id)) {
            throw new IllegalArgumentException(
                    "Không thể xóa ví này vì ví đang được sử dụng trong giao dịch. "
                    + "Vui lòng kiểm tra lịch sử giao dịch trước khi xóa.");
        }

        // 2. Kiểm tra khoản nợ
        if (debtRepository.existsByWallet_Id(id)) {
            throw new IllegalArgumentException(
                    "Không thể xóa ví này vì ví đang được liên kết với khoản nợ. "
                    + "Vui lòng kiểm tra các khoản nợ trước khi xóa.");
        }

        // 3. Kiểm tra lịch sử thanh toán nợ
        if (debtPaymentRepository.existsByWallet_Id(id)) {
            throw new IllegalArgumentException(
                    "Không thể xóa ví này vì ví đang được sử dụng trong lịch sử thanh toán nợ.");
        }

        // 4. Kiểm tra khoản góp mục tiêu tiết kiệm
        if (contributionRepository.existsByWallet_Id(id)) {
            throw new IllegalArgumentException(
                    "Không thể xóa ví này vì ví đang được sử dụng trong lịch sử góp tiền mục tiêu tiết kiệm.");
        }

        walletRepository.delete(wallet);
    }

    private void validateWallet(
            String name,
            String type,
            BigDecimal balance,
            String description
    ) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Tên ví không được để trống");
        }

        if (name.trim().length() > 100) {
            throw new IllegalArgumentException(
                    "Tên ví không được vượt quá 100 ký tự");
        }

        if (type == null || type.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Vui lòng chọn loại ví");
        }

        if (!type.equals("CASH")
                && !type.equals("BANK")
                && !type.equals("E_WALLET")
                && !type.equals("OTHER")) {
            throw new IllegalArgumentException(
                    "Loại ví không hợp lệ");
        }

        if (balance != null
                && balance.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException(
                    "Số dư không được nhỏ hơn 0");
        }

        if (description != null && description.length() > 255) {
            throw new IllegalArgumentException(
                    "Mô tả không được vượt quá 255 ký tự");
        }
    }
}
