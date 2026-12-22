document.addEventListener("DOMContentLoaded", function () {

    const tabs = document.querySelectorAll(".debt-tab");

    const activeSection =
        document.getElementById("activeDebtsSection");

    const paidSection =
        document.getElementById("paidDebtsSection");

    const cancelledSection =
        document.getElementById("cancelledDebtsSection");


    function showTab(tabName) {

        if (activeSection) {
            activeSection.style.display =
                tabName === "active"
                    ? "block"
                    : "none";
        }


        if (paidSection) {
            paidSection.style.display =
                tabName === "paid"
                    ? "block"
                    : "none";
        }


        if (cancelledSection) {
            cancelledSection.style.display =
                tabName === "cancelled"
                    ? "block"
                    : "none";
        }


        tabs.forEach(function (tab) {

            tab.classList.toggle(
                "active",
                tab.dataset.tab === tabName
            );

        });
    }


    tabs.forEach(function (tab) {

        tab.addEventListener("click", function () {

            showTab(
                tab.dataset.tab
            );

        });

    });


    // Tab mặc định
    showTab("active");
});