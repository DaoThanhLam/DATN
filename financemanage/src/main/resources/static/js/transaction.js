document.addEventListener("DOMContentLoaded", function () {

    const typeSelect =
        document.getElementById(
            "transactionType"
        );

    const subtypeGroup =
        document.getElementById(
            "transactionSubtypeGroup"
        );

    const subtypeSelect =
        document.getElementById(
            "transactionSubtype"
        );

    const refundSourceGroup =
        document.getElementById(
            "refundSourceGroup"
        );

    const refundSourceSelect =
        document.getElementById(
            "relatedTransactionId"
        );

    const refundAmountHint =
        document.getElementById(
            "refundAmountHint"
        );

    const categorySelect =
        document.getElementById(
            "transactionCategory"
        );

    const categoryIdInput =
        document.getElementById(
            "transactionCategoryId"
        );

    const refundCategoryDisplay =
        document.getElementById(
            "refundCategoryDisplay"
        );


    // =========================================================
    // CATEGORY OPTIONS
    // =========================================================

    function updateCategoryOptions(type) {

        if (!categorySelect) {
            return;
        }


        const options =
            categorySelect.querySelectorAll(
                "option[data-type]"
            );


        options.forEach(function (option) {

            option.hidden =
                option.dataset.type !== type;

        });
    }


    // =========================================================
    // SET CATEGORY
    // =========================================================

    function setCategory(
        categoryId
    ) {

        if (!categoryId) {
            return;
        }


        if (categorySelect) {

            categorySelect.value =
                String(categoryId);
        }


        if (categoryIdInput) {

            categoryIdInput.value =
                String(categoryId);
        }
    }


    // =========================================================
    // REFUND CATEGORY
    //
    // CATEGORY = CATEGORY KHOẢN CHI GỐC
    // =========================================================

    function updateRefundCategory() {

        if (!refundSourceSelect) {
            return;
        }


        const selectedOption =
            refundSourceSelect.options[
                refundSourceSelect.selectedIndex
            ];


        if (!selectedOption
            || !selectedOption.value) {

            if (categoryIdInput) {
                categoryIdInput.value = "";
            }


            if (refundCategoryDisplay) {

                refundCategoryDisplay.value = "";
            }


            return;
        }


        const categoryId =
            selectedOption.dataset.categoryId;


        const categoryName =
            selectedOption.dataset.categoryName;


        if (categoryId) {

            setCategory(
                categoryId
            );
        }


        if (refundCategoryDisplay) {

            refundCategoryDisplay.value =
                categoryName || "";
        }
    }


    // =========================================================
    // SHOW REFUND UI
    // =========================================================

    function showRefundUI() {

        if (subtypeGroup) {
            subtypeGroup.style.display = "";
        }


        if (refundSourceGroup) {
            refundSourceGroup.style.display = "";
        }


        if (refundSourceSelect) {
            refundSourceSelect.required = true;
        }


        if (refundAmountHint) {
            refundAmountHint.style.display = "";
        }


        // =====================================================
        // REFUND:
        // CATEGORY PHẢI LÀ EXPENSE CATEGORY CỦA KHOẢN GỐC
        // =====================================================

        updateCategoryOptions(
            "EXPENSE"
        );


        // Select danh mục không cho user sửa

        if (categorySelect) {

            categorySelect.style.display =
                "none";

            categorySelect.required =
                false;
        }


        // Hiện input readonly

        if (refundCategoryDisplay) {

            refundCategoryDisplay.style.display =
                "";
        }


        updateRefundCategory();
    }


    // =========================================================
    // SHOW NORMAL EXPENSE UI
    // =========================================================

    function showExpenseUI() {

        if (subtypeGroup) {
            subtypeGroup.style.display = "none";
        }


        if (refundSourceGroup) {
            refundSourceGroup.style.display = "none";
        }


        if (refundSourceSelect) {

            refundSourceSelect.required =
                false;

            refundSourceSelect.value = "";
        }


        if (refundAmountHint) {
            refundAmountHint.style.display =
                "none";
        }


        if (refundCategoryDisplay) {

            refundCategoryDisplay.style.display =
                "none";

            refundCategoryDisplay.value =
                "";
        }


        if (categorySelect) {

            categorySelect.style.display =
                "";

            categorySelect.required =
                true;
        }


        updateCategoryOptions(
            "EXPENSE"
        );


        // Nếu category hiện tại không phải expense
        // thì xóa.

        const selectedOption =
            categorySelect
                ? categorySelect.options[
                    categorySelect.selectedIndex
                ]
                : null;


        if (!selectedOption
            || selectedOption.dataset.type
                !== "EXPENSE") {

            if (categorySelect) {
                categorySelect.value = "";
            }

            if (categoryIdInput) {
                categoryIdInput.value = "";
            }

        } else {

            if (categoryIdInput) {
                categoryIdInput.value =
                    categorySelect.value;
            }
        }
    }


    // =========================================================
    // SHOW NORMAL INCOME UI
    // =========================================================

    function showNormalIncomeUI() {

        if (subtypeGroup) {
            subtypeGroup.style.display = "";
        }


        if (refundSourceGroup) {
            refundSourceGroup.style.display =
                "none";
        }


        if (refundSourceSelect) {

            refundSourceSelect.required =
                false;

            refundSourceSelect.value = "";
        }


        if (refundAmountHint) {
            refundAmountHint.style.display =
                "none";
        }


        if (refundCategoryDisplay) {

            refundCategoryDisplay.style.display =
                "none";

            refundCategoryDisplay.value =
                "";
        }


        if (categorySelect) {

            categorySelect.style.display =
                "";

            categorySelect.required =
                true;
        }


        updateCategoryOptions(
            "INCOME"
        );


        const selectedOption =
            categorySelect
                ? categorySelect.options[
                    categorySelect.selectedIndex
                ]
                : null;


        if (!selectedOption
            || selectedOption.dataset.type
                !== "INCOME") {

            if (categorySelect) {
                categorySelect.value = "";
            }

            if (categoryIdInput) {
                categoryIdInput.value = "";
            }

        } else {

            if (categoryIdInput) {

                categoryIdInput.value =
                    categorySelect.value;
            }
        }
    }


    // =========================================================
    // UPDATE UI
    // =========================================================

    function updateTransactionUI() {

        const type =
            typeSelect
                ? typeSelect.value
                : "";


        const subtype =
            subtypeSelect
                ? subtypeSelect.value
                : "NORMAL";


        // =====================================================
        // EXPENSE
        // =====================================================

        if (type === "EXPENSE") {

            if (subtypeSelect) {

                subtypeSelect.value =
                    "NORMAL";
            }


            showExpenseUI();

            return;
        }


        // =====================================================
        // INCOME
        // =====================================================

        if (type === "INCOME") {

            if (subtype === "REFUND") {

                showRefundUI();

            } else {

                showNormalIncomeUI();
            }

            return;
        }


        // =====================================================
        // CHƯA CHỌN
        // =====================================================

        if (subtypeGroup) {
            subtypeGroup.style.display =
                "none";
        }


        if (refundSourceGroup) {
            refundSourceGroup.style.display =
                "none";
        }


        if (refundCategoryDisplay) {

            refundCategoryDisplay.style.display =
                "none";
        }


        if (categorySelect) {

            categorySelect.style.display =
                "";

            categorySelect.required =
                true;
        }


        if (refundSourceSelect) {

            refundSourceSelect.required =
                false;
        }


        if (refundAmountHint) {

            refundAmountHint.style.display =
                "none";
        }
    }


    // =========================================================
    // TYPE EVENT
    // =========================================================

    if (typeSelect) {

        typeSelect.addEventListener(
            "change",
            updateTransactionUI
        );
    }


    // =========================================================
    // SUBTYPE EVENT
    // =========================================================

    if (subtypeSelect) {

        subtypeSelect.addEventListener(
            "change",
            updateTransactionUI
        );
    }


    // =========================================================
    // REFUND SOURCE EVENT
    // =========================================================

    if (refundSourceSelect) {

        refundSourceSelect.addEventListener(
            "change",
            function () {

                updateRefundCategory();

            }
        );
    }


    // =========================================================
    // CATEGORY EVENT
    // =========================================================

    if (categorySelect) {

        categorySelect.addEventListener(
            "change",
            function () {

                const type =
                    typeSelect
                        ? typeSelect.value
                        : "";

                const subtype =
                    subtypeSelect
                        ? subtypeSelect.value
                        : "NORMAL";


                // Không cho sửa category khi REFUND

                if (type === "INCOME"
                    && subtype === "REFUND") {

                    updateRefundCategory();

                    return;
                }


                if (categoryIdInput) {

                    categoryIdInput.value =
                        categorySelect.value;
                }
            }
        );
    }


    // =========================================================
    // INIT
    // =========================================================

    updateTransactionUI();

});

document.addEventListener("DOMContentLoaded", function () {

    const walletSelect = document.getElementById("transactionWallet");
    const balanceDisplay = document.getElementById("selectedWalletBalance");

    if (!walletSelect || !balanceDisplay) return;

    function updateSelectedWalletBalance() {

        const selectedOption =
            walletSelect.options[walletSelect.selectedIndex];

        if (!selectedOption || !selectedOption.value) {
            balanceDisplay.style.display = "none";
            balanceDisplay.textContent = "";
            return;
        }

        const balance = Number(selectedOption.dataset.balance || 0);

        const formattedBalance = new Intl.NumberFormat("vi-VN", {
            maximumFractionDigits: 2
        }).format(balance);

        balanceDisplay.textContent =
            "Số dư hiện tại: " + formattedBalance + " ₫";

        balanceDisplay.style.display = "block";
    }

    // Khi thay đổi ví
    walletSelect.addEventListener("change", updateSelectedWalletBalance);

    // Hiển thị số dư của ví đã được chọn sẵn khi sửa giao dịch
    updateSelectedWalletBalance();
});


  function confirmDelete() {
        return confirm(
            "Bạn có chắc chắn muốn xóa giao dịch này không?"
        );
    }

    document.addEventListener("DOMContentLoaded", function () {
        const searchInput = document.getElementById("transactionSearch");
        const table = document.getElementById("transactionTable");
        const countElement = document.getElementById("transactionCount");

        if (!searchInput || !table) return;

        const tbody = table.querySelector("tbody");
        const rows = Array.from(
            tbody.querySelectorAll("tr.transaction-row")
        );

        // Tạo dòng thông báo khi không tìm thấy giao dịch
        const emptyRow = document.createElement("tr");
        emptyRow.className = "search-empty-row";
        emptyRow.style.display = "none";

        const emptyCell = document.createElement("td");
        emptyCell.colSpan = 7;
        emptyCell.textContent = "Không tìm thấy giao dịch phù hợp.";
        emptyRow.appendChild(emptyCell);
        tbody.appendChild(emptyRow);

        // Lưu tổng số giao dịch ban đầu
        const totalCount = rows.length;

        function filterTransactions() {
            const keyword = searchInput.value
                .trim()
                .toLocaleLowerCase("vi");

            let visibleCount = 0;

            rows.forEach(function (row) {
                const searchableText = [
                    row.cells[1]?.innerText,
                    row.cells[2]?.innerText,
                    row.cells[5]?.innerText
                ].join(" ").toLocaleLowerCase("vi");

                const matches = searchableText.includes(keyword);

                row.style.display = matches ? "" : "none";

                if (matches) visibleCount++;
            });

            emptyRow.style.display =
                visibleCount === 0 ? "" : "none";

            if (countElement) {
                countElement.textContent = visibleCount;
            }

        }

        searchInput.addEventListener("input", filterTransactions);


        // Hiển thị tổng số ban đầu
        if (countElement) {
            countElement.textContent = totalCount;
        }
    });