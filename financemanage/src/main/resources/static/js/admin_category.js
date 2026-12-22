/* =========================================
   COLOR PICKER
========================================= */

document.addEventListener("DOMContentLoaded", function () {

    const colorPicker =
        document.getElementById("categoryColorPicker");

    const colorInput =
        document.getElementById("categoryColor");

    if (!colorPicker || !colorInput) {
        return;
    }

    colorPicker.addEventListener(
        "input",
        function () {

            colorInput.value = this.value;

        }
    );

    colorInput.addEventListener(
        "input",
        function () {

            const value =
                this.value.trim();

            if (
                /^#[0-9A-Fa-f]{6}$/.test(value)
            ) {

                colorPicker.value = value;

            }

        }
    );

});


/* =========================================
   FILTER CATEGORY
========================================= */

function filterCategories() {

    const searchInput =
        document.getElementById("searchInput");

    const typeFilter =
        document.getElementById("typeFilter");

    const statusFilter =
        document.getElementById("statusFilter");

    if (
        !searchInput ||
        !typeFilter ||
        !statusFilter
    ) {
        return;
    }

    const search =
        searchInput.value
            .toLowerCase()
            .trim();

    const type =
        typeFilter.value;

    const status =
        statusFilter.value;

    const rows =
        document.querySelectorAll(
            ".category-row"
        );

    rows.forEach(function (row) {

        const name =
            (row.dataset.name || "")
                .toLowerCase();

        const rowType =
            row.dataset.type || "";

        const rowStatus =
            row.dataset.status || "";

        const matchSearch =
            name.includes(search);

        const matchType =
            type === "" ||
            rowType === type;

        const matchStatus =
            status === "" ||
            rowStatus === status;

        row.style.display =
            matchSearch &&
            matchType &&
            matchStatus
                ? ""
                : "none";
    });
}