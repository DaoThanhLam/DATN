
package com.vn.financemanage.service.chat;

import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.Locale;

@Component
public class ChatbotToolRegistry {

    public enum ToolName {
        CREATE_TRANSACTION,
        WALLET_BALANCES,
        MONTHLY_SUMMARY,
        CATEGORY_SPENDING,
        BUDGET_STATUS,
        SAVING_GOALS,
        BUDGET_AND_SAVINGS,
        DEBT_SUMMARY
    }

    public ToolName detectTool(String message) {
        if (message == null || message.isBlank()) {
            return null;
        }

        String text = normalize(message);

        // 1. Chỉ nhận diện tạo giao dịch khi có câu lệnh rõ ràng.
        if (containsAny(text,
                "ghi lai giao dich",
                "ghi nhan giao dich",
                "them giao dich",
                "tao giao dich",
                "luu giao dich",
                "nhap giao dich",
                "ghi lai khoan chi",
                "ghi lai khoan thu",
                "ghi nhan khoan chi",
                "ghi nhan khoan thu",
                "them khoan chi",
                "them khoan thu",
                "tao khoan chi",
                "tao khoan thu",
                "ghi lai chi tieu",
                "ghi lai thu nhap",
                "ghi nhan chi tieu",
                "ghi nhan thu nhap")) {

            return ToolName.CREATE_TRANSACTION;
        }

        // 2. Ngân sách kết hợp tiết kiệm.
        if (containsAny(text,
                "phan tich ngan sach va tinh hinh tiet kiem",
                "ngan sach va tiet kiem",
                "tinh hinh ngan sach va tiet kiem",
                "danh gia ngan sach va muc tieu tiet kiem")) {

            return ToolName.BUDGET_AND_SAVINGS;
        }

        // 3. Số dư ví.
        if (containsAny(text,
                "so du vi",
                "so du cac vi",
                "so tien trong vi",
                "danh sach vi",
                "cac vi cua toi",
                "vi tien cua toi",
                "tong so du")) {

            return ToolName.WALLET_BALANCES;
        }

        // 4. Tổng quan thu nhập và chi tiêu.
        // Không dùng các cụm từ tạo giao dịch ở nhóm này.
        if (containsAny(text,
                "tong quan tai chinh",
                "tong ket tai chinh",
                "phan tich thu chi",
                "thu nhap",
                "tong chi tieu",
                "chi tieu thang",
                "chi tieu tuan",
                "thang nay toi da",
                "thang truoc toi da",
                "bao nhieu tien",
                "tinh hinh tai chinh")) {

            return ToolName.MONTHLY_SUMMARY;
        }

        // 5. Chi tiêu theo danh mục.
        if (containsAny(text,
                "danh muc chi",
                "danh muc nao toi dang chi tieu nhieu nhat",
                "chi tieu theo danh muc",
                "chi nhieu nhat vao",
                "ton tien vao dau",
                "khoan chi lon nhat")) {

            return ToolName.CATEGORY_SPENDING;
        }

        // 6. Ngân sách.
        if (containsAny(text,
                "ngan sach",
                "da dung bao nhieu ngan sach",
                "ngan sach con lai",
                "vuot ngan sach")) {

            return ToolName.BUDGET_STATUS;
        }

        // 7. Mục tiêu tiết kiệm.
        if (containsAny(text,
                "muc tieu tiet kiem",
                "tien tiet kiem",
                "tien da tiet kiem",
                "tien con thieu",
                "tien con lai de dat muc tieu",
                "tien do tiet kiem")) {

            return ToolName.SAVING_GOALS;
        }

        // 8. Khoản nợ.
        if (containsAny(text,
                "khoan no",
                "con no",
                "dang no",
                "tra no",
                "cho vay",
                "khoan vay",
                "nguoi no toi",
                "toi dang no",
                "con phai tra",
                "con phai thu")) {

            return ToolName.DEBT_SUMMARY;
        }

        return null;
    }

    private String normalize(String message) {
        String text = message.toLowerCase(Locale.ROOT).trim();

        text = Normalizer.normalize(
                text,
                Normalizer.Form.NFD
        );

        text = text.replaceAll("\\p{M}", "");
        text = text.replace('đ', 'd');

        return text.replaceAll("\\s+", " ");
    }

    private boolean containsAny(String text, String... keywords) {
        for (String keyword : keywords) {
            if (text.contains(keyword)) {
                return true;
            }
        }

        return false;
    }
}
