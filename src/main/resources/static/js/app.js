document.addEventListener("DOMContentLoaded", function () {
    var root = document.documentElement;
    var storedTheme = null;
    try { storedTheme = localStorage.getItem("eventcraft-theme"); } catch (ignore) { }
    if (storedTheme === "dark" || storedTheme === "light") root.dataset.theme = storedTheme;

    document.querySelectorAll("[data-theme-toggle]").forEach(function (button) {
        button.addEventListener("click", function () {
            var next = root.dataset.theme === "dark" ? "light" : "dark";
            root.dataset.theme = next;
            try { localStorage.setItem("eventcraft-theme", next); } catch (ignore) { }
        });
    });

    var menuToggle = document.querySelector("[data-menu-toggle]");
    var menu = document.querySelector("[data-site-menu]");
    if (menuToggle && menu) {
        menuToggle.addEventListener("click", function () {
            var expanded = menuToggle.getAttribute("aria-expanded") === "true";
            menuToggle.setAttribute("aria-expanded", String(!expanded));
            menu.classList.toggle("is-open", !expanded);
        });
    }

    var dialog = document.querySelector("[data-confirm-dialog]");
    var pendingForm = null;
    document.querySelectorAll("form[data-confirm]").forEach(function (form) {
        form.addEventListener("submit", function (event) {
            if (!form.dataset.confirm || !dialog || !dialog.showModal) return;
            event.preventDefault();
            pendingForm = form;
            dialog.querySelector("[data-confirm-message]").textContent = form.dataset.confirm;
            dialog.showModal();
        });
    });
    if (dialog) {
        dialog.addEventListener("close", function () {
            if (dialog.returnValue === "confirm" && pendingForm) {
                var form = pendingForm;
                pendingForm = null;
                form.removeAttribute("data-confirm");
                form.requestSubmit();
            }
        });
    }

    var search = document.querySelector("[data-event-search]");
    var status = document.querySelector("[data-status-filter]");
    function filterEvents() {
        var term = search ? search.value.trim().toLocaleLowerCase("id") : "";
        var selected = status ? status.value : "";
        document.querySelectorAll("[data-event-row]").forEach(function (row) {
            row.hidden = !(row.dataset.name.indexOf(term) !== -1
                && (!selected || row.dataset.status === selected));
        });
    }
    if (search) search.addEventListener("input", filterEvents);
    if (status) status.addEventListener("change", filterEvents);

    document.querySelectorAll("[data-date-near]").forEach(function (label) {
        var dateText = label.closest("[data-event-row]").dataset.date;
        var eventDate = new Date(dateText + "T00:00:00");
        var today = new Date();
        today.setHours(0, 0, 0, 0);
        var dayGap = Math.round((eventDate.getTime() - today.getTime()) / 86400000);
        if (dayGap === 0) label.textContent = "Hari ini";
        else if (dayGap > 0 && dayGap <= 3) label.textContent = "H-" + dayGap;
    });

    document.querySelectorAll("[data-disable-submit]").forEach(function (form) {
        form.addEventListener("submit", function () {
            var submit = form.querySelector('button[type="submit"]');
            if (!submit) return;
            submit.disabled = true;
            submit.dataset.originalText = submit.textContent;
            submit.textContent = submit.dataset.loadingText || "Memproses...";
        });
    });
    document.querySelectorAll("[data-loading-button]").forEach(function (button) {
        button.closest("form").addEventListener("submit", function () {
            button.disabled = true;
            button.innerHTML = '<span class="spinner" aria-hidden="true"></span>' + button.dataset.loadingText;
        });
    });

    document.querySelectorAll("[data-password-toggle]").forEach(function (button) {
        button.addEventListener("click", function () {
            var input = document.getElementById(button.dataset.passwordToggle);
            if (!input) return;
            var show = input.type === "password";
            input.type = show ? "text" : "password";
            button.textContent = show ? "Sembunyikan" : "Lihat";
            button.setAttribute("aria-label", show ? "Sembunyikan password" : "Tampilkan password");
        });
    });

    var strengthInput = document.querySelector("[data-strength-input]");
    if (strengthInput) {
        strengthInput.addEventListener("input", function () {
            var value = strengthInput.value;
            var score = (value.length >= 8 ? 1 : 0) + (/[A-Za-z]/.test(value) ? 1 : 0)
                + (/\d/.test(value) ? 1 : 0) + (/[^A-Za-z0-9]/.test(value) ? 1 : 0);
            var bar = document.querySelector("[data-strength-bar]");
            var label = document.querySelector("[data-strength-label]");
            bar.dataset.level = score < 2 ? "weak" : score < 4 ? "medium" : "strong";
            bar.style.width = (score * 25) + "%";
            label.textContent = score < 2 ? "Password lemah" : score < 4 ? "Password cukup kuat" : "Password kuat";
        });
    }

    document.querySelectorAll("[data-copy-promo]").forEach(function (button) {
        button.addEventListener("click", function () {
            var text = document.querySelector(".promo-content").textContent;
            var feedback = document.querySelector("[data-copy-feedback]");
            if (!navigator.clipboard || !navigator.clipboard.writeText) {
                feedback.textContent = "Penyalinan tidak tersedia di browser ini.";
                return;
            }
            navigator.clipboard.writeText(text).then(function () {
                feedback.textContent = "Tersalin!";
                window.setTimeout(function () { feedback.textContent = ""; }, 2500);
            }).catch(function () {
                feedback.textContent = "Gagal menyalin. Salin teks secara manual.";
            });
        });
    });
    document.querySelectorAll("[data-print]").forEach(function (button) {
        button.addEventListener("click", function () { window.print(); });
    });

    document.querySelectorAll(".flash, .alert").forEach(function (notice) {
        var close = document.createElement("button");
        close.type = "button";
        close.className = "notice-close";
        close.setAttribute("aria-label", "Tutup pemberitahuan");
        close.textContent = "×";
        close.addEventListener("click", function () { notice.remove(); });
        notice.appendChild(close);
        window.setTimeout(function () {
            notice.classList.add("notice-hidden");
            window.setTimeout(function () { notice.remove(); }, 400);
        }, 6000);
    });

    document.querySelectorAll("[data-checklist-deadline]").forEach(function (row) {
        var due = new Date(row.dataset.checklistDeadline + "T00:00:00");
        var today = new Date();
        today.setHours(0, 0, 0, 0);
        if (row.dataset.checklistDone === "false" && due < today) row.classList.add("deadline-overdue");
    });

    var start = document.getElementById("startTime");
    var end = document.getElementById("endTime");
    if (start && end) {
        var validateTime = function () {
            end.setCustomValidity(end.value && start.value && end.value <= start.value
                ? "Jam selesai harus setelah jam mulai pada hari yang sama" : "");
        };
        start.addEventListener("change", validateTime);
        end.addEventListener("change", validateTime);
    }
});
