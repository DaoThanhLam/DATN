document.addEventListener("DOMContentLoaded", function () {

    // =========================================
    // 1. BỘ LỌC NGÀY
    // =========================================
    const periodSelect = document.getElementById("statsPeriod");
    const customStart = document.getElementById("customStartField");
    const customEnd = document.getElementById("customEndField");

    function toggleCustomDates() {
        if (!periodSelect || !customStart || !customEnd) {
            return;
        }

        const isCustom = periodSelect.value === "custom";

        customStart.classList.toggle("show", isCustom);
        customEnd.classList.toggle("show", isCustom);
    }

    if (periodSelect) {
        periodSelect.addEventListener("change", toggleCustomDates);
        toggleCustomDates();
    }

    // =========================================
    // 2. LẤY DỮ LIỆU TỪ THYMELEAF
    // =========================================
    // Giá trị phía sau dấu */ là dữ liệu mặc định
    // để JavaScript không bị lỗi trước khi Thymeleaf xử lý.

    const chartData = window.statisticsChartData || {};

    const chartLabels = chartData.chartLabels || [];
    const chartIncome = chartData.chartIncome || [];
    const chartExpense = chartData.chartExpense || [];

    const categoryLabels = chartData.categoryLabels || [];
    const categoryValues = chartData.categoryValues || [];
    const categoryColors = chartData.categoryColors || [];

    // =========================================
    // 3. ĐỊNH DẠNG TIỀN VIỆT NAM
    // =========================================
    const formatter = new Intl.NumberFormat("vi-VN", {
        maximumFractionDigits: 0
    });

    function formatMoney(value) {
        return formatter.format(Number(value) || 0) + " ₫";
    }

    // =========================================
    // 4. BIỂU ĐỒ THU NHẬP VÀ CHI TIÊU
    // =========================================
    const incomeCanvas =
        document.getElementById("incomeExpenseChart");

    if (
        incomeCanvas &&
        typeof Chart !== "undefined" &&
        Array.isArray(chartLabels) &&
        chartLabels.length > 0
    ) {
        new Chart(incomeCanvas, {
            type: "line",

            data: {
                labels: chartLabels,

                datasets: [
                    {
                        label: "Thu nhập",
                        data: chartIncome,

                        borderColor: "#17a673",
                        backgroundColor: "rgba(23, 166, 115, 0.10)",

                        fill: true,
                        tension: 0.3,
                        borderWidth: 2.5,
                        pointRadius: 2,
                        pointHoverRadius: 5
                    },
                    {
                        label: "Chi tiêu",
                        data: chartExpense,

                        borderColor: "#e05a65",
                        backgroundColor: "rgba(224, 90, 101, 0.08)",

                        fill: true,
                        tension: 0.3,
                        borderWidth: 2.5,
                        pointRadius: 2,
                        pointHoverRadius: 5
                    }
                ]
            },

            options: {
                responsive: true,
                maintainAspectRatio: false,

                interaction: {
                    intersect: false,
                    mode: "index"
                },

                plugins: {
                    legend: {
                        display: false
                    },

                    tooltip: {
                        callbacks: {
                            label: function (context) {
                                return context.dataset.label
                                    + ": "
                                    + formatMoney(context.raw);
                            }
                        }
                    }
                },

                scales: {
                    y: {
                        beginAtZero: true,

                        ticks: {
                            callback: function (value) {
                                if (Number(value) >= 1000000) {
                                    return (
                                        Number(value) / 1000000
                                    ).toLocaleString("vi-VN") + " tr";
                                }

                                return formatter.format(Number(value) || 0);
                            }
                        },

                        grid: {
                            color: "#edf0f5"
                        }
                    },

                    x: {
                        grid: {
                            display: false
                        }
                    }
                }
            }
        });
    }

    // =========================================
    // 5. BIỂU ĐỒ TRÒN CƠ CẤU CHI TIÊU
    // =========================================
    const categoryCanvas =
        document.getElementById("expenseCategoryChart");

    if (
        categoryCanvas &&
        typeof Chart !== "undefined" &&
        Array.isArray(categoryLabels) &&
        categoryLabels.length > 0
    ) {
        new Chart(categoryCanvas, {
            type: "doughnut",

            data: {
                labels: categoryLabels,

                datasets: [
                    {
                        data: categoryValues,
                        backgroundColor: categoryColors,

                        borderWidth: 3,
                        borderColor: "#ffffff",
                        hoverOffset: 6
                    }
                ]
            },

            options: {
                responsive: true,
                maintainAspectRatio: false,
                cutout: "67%",

                plugins: {
                    legend: {
                        display: false
                    },

                    tooltip: {
                        callbacks: {
                            label: function (context) {
                                return context.label
                                    + ": "
                                    + formatMoney(context.raw);
                            }
                        }
                    }
                }
            }
        });
    }

});