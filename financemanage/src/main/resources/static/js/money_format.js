// =====================================================
// ĐỊNH DẠNG TIỀN VND
// Ví dụ: 1500000 -> 1.500.000
// =====================================================

function formatMoneyInput(displayInput, hiddenInput) {

    if (!displayInput || !hiddenInput) return;

    // Chuyển số chuẩn từ Backend thành định dạng Việt Nam
    function formatInitialValue(value) {
        if (!value) return "";

        // Bỏ phần thập phân .00
        const integerPart = String(value)
            .split(".")[0]
            .replace(/\D/g, "");

        // Định dạng dấu chấm phân cách hàng nghìn
        return integerPart.replace(
            /\B(?=(\d{3})+(?!\d))/g,
            "."
        );
    }

    // Chuyển dữ liệu hiển thị thành số chuẩn để gửi Backend
    function normalizeValue(value) {
        const parts = value.split(",");
        const integerPart = (parts[0] || "").replace(/\./g, "");
        const decimalPart = parts[1] || "";

        if (!integerPart && !decimalPart) return "";

        return (integerPart || "0") +
            (value.includes(",") && decimalPart !== ""
                ? "." + decimalPart
                : "");
    }

    // Đếm số chữ số và dấu phẩy trước vị trí con trỏ
    function countCharacters(value) {
        return (value.match(/[\d,]/g) || []).length;
    }

    // Tìm vị trí con trỏ sau khi định dạng
    function findCursorPosition(value, count) {
        let current = 0;

        for (let i = 0; i < value.length; i++) {
            if (/[\d,]/.test(value[i])) {
                current++;
            }

            if (current >= count) {
                return i + 1;
            }
        }

        return value.length;
    }

    // Khởi tạo giá trị khi mở form
    displayInput.value = formatInitialValue(hiddenInput.value);

    displayInput.addEventListener("input", function () {

        const oldValue = displayInput.value;
        const cursor = displayInput.selectionStart;

        const characterCount = countCharacters(
            oldValue.substring(0, cursor)
        );

        // Chỉ cho nhập số và một dấu phẩy thập phân
        let cleaned = oldValue.replace(/[^\d,]/g, "");

        const commaIndex = cleaned.indexOf(",");

        if (commaIndex !== -1) {
            cleaned =
                cleaned.substring(0, commaIndex + 1) +
                cleaned.substring(commaIndex + 1).replace(/,/g, "");
        }

        const parts = cleaned.split(",");

        let integerPart = parts[0].replace(/^0+(?=\d)/, "");
        const decimalPart = parts.length > 1
            ? parts[1].slice(0, 2)
            : "";

        // Thêm dấu chấm phân cách hàng nghìn
        const formattedInteger = integerPart.replace(
            /\B(?=(\d{3})+(?!\d))/g,
            "."
        );

        const formattedValue = formattedInteger +
            (cleaned.includes(",") ? "," + decimalPart : "");

        displayInput.value = formattedValue;

        // Cập nhật giá trị chuẩn gửi Backend
        hiddenInput.value = normalizeValue(formattedValue);

        // Giữ vị trí con trỏ khi nhập giữa số
        const newPosition = findCursorPosition(
            formattedValue,
            characterCount
        );

        displayInput.setSelectionRange(newPosition, newPosition);
    });

    // Đồng bộ lại dữ liệu khi người dùng rời ô nhập
    displayInput.addEventListener("blur", function () {
        hiddenInput.value = normalizeValue(displayInput.value);
    });
}


// Khởi tạo các ô nhập tiền
document.addEventListener("DOMContentLoaded", function () {

    formatMoneyInput(
        document.getElementById("walletBalanceDisplay"),
        document.getElementById("walletBalance")
    );

    formatMoneyInput(
        document.getElementById("transactionAmountDisplay"),
        document.getElementById("transactionAmount")
    );
    formatMoneyInput(
            document.getElementById("amountDisplay"),
            document.getElementById("amount")
        );
    // 4. Khoản nợ (tạo và chỉnh sửa)
    formatMoneyInput(
        document.getElementById("debtOriginalAmountDisplay"),
        document.getElementById("debtOriginalAmount")
    );

    // 5. Thanh toán khoản nợ
    formatMoneyInput(
        document.getElementById("paymentAmountDisplay"),
        document.getElementById("paymentAmount")
    );
    // 6. Tạo mục tiêu
    formatMoneyInput(
        document.getElementById("createTargetAmountDisplay"),
        document.getElementById("createTargetAmount")
    );

    // 7. Sửa mục tiêu
    formatMoneyInput(
        document.getElementById("editTargetAmountDisplay"),
        document.getElementById("editTargetAmount")
    );

    // 8. Góp tiền vào mục tiêu
    formatMoneyInput(
        document.getElementById("contributionAmountDisplay"),
        document.getElementById("contributionAmount")
    );
});
