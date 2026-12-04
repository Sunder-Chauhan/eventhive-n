// Shared Auth Helpers for login.html & signup.html

window.EventHiveAuth = (() => {
    const USER_STORAGE_KEY = "eventhiveUser";

    function isValidEmail(email) {
        return /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email);
    }

    function showMessage(element, text, type) {
        if (!element) return;
        element.textContent = text;
        element.className = `form-message ${type}`;
        element.hidden = false;
    }

    function clearMessage(element) {
        if (!element) return;
        element.textContent = "";
        element.className = "form-message";
        element.hidden = true;
    }

    function saveUserSession(data) {
        const userSession = {
            id: data.id,
            fullName: data.fullName,
            email: data.email,
            role: data.role
        };
        localStorage.setItem(USER_STORAGE_KEY, JSON.stringify(userSession));
        return userSession;
    }

    function initSessionNotice({ noticeEl, textEl, logoutBtn, messageEl }) {
        if (!noticeEl || !textEl) return;

        try {
            const raw = localStorage.getItem(USER_STORAGE_KEY);
            if (!raw) {
                noticeEl.hidden = true;
            } else {
                const user = JSON.parse(raw);
                if (user && user.email) {
                    const displayName = user.fullName || user.email;
                    const roleSuffix = user.role ? ` (${user.role})` : "";
                    textEl.textContent = `Signed in as ${displayName}${roleSuffix}`;
                    const sessionLink = noticeEl.querySelector(".session-link");
                    const roleUpper = (user.role || "").toUpperCase();
                    if (sessionLink && roleUpper === "ADMIN") {
                        sessionLink.href = "admin-dashboard.html";
                        sessionLink.textContent = "Go to Admin Panel →";
                    } else if (sessionLink && roleUpper === "ORGANIZER") {
                        sessionLink.href = "organizer-dashboard.html";
                        sessionLink.textContent = "Go to Organizer Panel →";
                    } else if (sessionLink && roleUpper === "STUDENT") {
                        sessionLink.href = "student-dashboard.html";
                        sessionLink.textContent = "Go to Dashboard →";
                    }
                    noticeEl.hidden = false;
                }
            }
        } catch {
            localStorage.removeItem(USER_STORAGE_KEY);
            noticeEl.hidden = true;
        }

        if (logoutBtn) {
            logoutBtn.addEventListener("click", () => {
                localStorage.removeItem(USER_STORAGE_KEY);
                noticeEl.hidden = true;
                showMessage(messageEl, "You have been signed out.", "success");
                window.dispatchEvent(new CustomEvent("eventhive:auth-changed"));
            });
        }

        window.addEventListener("eventhive:auth-changed", () => {
            if (!localStorage.getItem(USER_STORAGE_KEY)) {
                noticeEl.hidden = true;
                showMessage(messageEl, "You have been signed out.", "success");
            }
        });
    }

    function initPasswordToggles() {
        document.querySelectorAll("[data-toggle-password]").forEach((btn) => {
            const targetId = btn.getAttribute("data-toggle-password");
            const input = document.getElementById(targetId);
            if (!input) return;

            btn.addEventListener("click", () => {
                const isHidden = input.type === "password";
                input.type = isHidden ? "text" : "password";
                btn.textContent = isHidden ? "Hide" : "Show";
                btn.setAttribute(
                    "aria-label",
                    isHidden ? "Hide password" : "Show password"
                );
            });
        });
    }

    return {
        isValidEmail,
        showMessage,
        clearMessage,
        saveUserSession,
        initSessionNotice,
        initPasswordToggles
    };
})();
