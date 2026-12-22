function toggleWalletMenu(button) {

    const menu =
        button.parentElement.querySelector(".wallet-menu");

    document
        .querySelectorAll(".wallet-menu")
        .forEach(function (item) {

            if (item !== menu) {
                item.classList.remove("show");
            }

        });

    menu.classList.toggle("show");
}


document.addEventListener(
    "click",
    function (event) {

        if (!event.target.closest(".wallet-menu-container")) {

            document
                .querySelectorAll(".wallet-menu")
                .forEach(function (menu) {

                    menu.classList.remove("show");

                });
        }

    }
);

