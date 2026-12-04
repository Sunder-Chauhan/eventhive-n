// EventHive Login Page Logic

const auth = window.EventHiveAuth;

const loginForm = document.getElementById("loginForm");
const emailInput = document.getElementById("email");
const passwordInput = document.getElementById("password");
const loginSubmitBtn = document.getElementById("loginSubmitBtn");
const loginMessage = document.getElementById("loginMessage");
const sessionNotice = document.getElementById("sessionNotice");
const sessionUserText = document.getElementById("sessionUserText");
const logoutBtn = document.getElementById("logoutBtn");

function setSubmitting(isSubmitting) {
    loginSubmitBtn.disabled = isSubmitting;
    loginSubmitBtn.innerHTML = isSubmitting
        ? "Signing In..."
        : "Sign In <span>→</span>";
}

auth.initPasswordToggles();
auth.initSessionNotice({
    noticeEl: sessionNotice,
    textEl: sessionUserText,
    logoutBtn,
    messageEl: loginMessage
});

if (loginForm) {
    loginForm.addEventListener("submit", async (event) => {
        event.preventDefault();
        auth.clearMessage(loginMessage);

        const email = emailInput.value.trim();
        const password = passwordInput.value;

        if (!email) {
            auth.showMessage(loginMessage, "Please enter your email address.", "error");
            emailInput.focus();
            return;
        }

        if (!auth.isValidEmail(email)) {
            auth.showMessage(loginMessage, "Please enter a valid email address.", "error");
            emailInput.focus();
            return;
        }

        if (!password) {
            auth.showMessage(loginMessage, "Please enter your password.", "error");
            passwordInput.focus();
            return;
        }

        setSubmitting(true);

        try {
            const response = await fetch("/api/users/login", {
                method: "POST",
                headers: {
                    "Content-Type": "application/json"
                },
                body: JSON.stringify({ email, password })
            });

            const data = await response.json().catch(() => ({}));

            if (!response.ok) {
                auth.showMessage(
                    loginMessage,
                    data.message || "Invalid email or password.",
                    "error"
                );
                setSubmitting(false);
                return;
            }

            auth.saveUserSession(data);
            window.dispatchEvent(new CustomEvent("eventhive:auth-changed"));

            const welcomeName = data.fullName || data.email || "back";
            const roleUpper = (data.role || "").toUpperCase();
            let destination = "/events.html";
            let destLabel = "events";
            if (roleUpper === "ADMIN") {
                destination = "/admin-dashboard.html";
                destLabel = "the Admin Control Center";
            } else if (roleUpper === "ORGANIZER") {
                destination = "/organizer-dashboard.html";
                destLabel = "your Organizer Dashboard";
            } else if (roleUpper === "STUDENT") {
                destination = "/student-dashboard.html";
                destLabel = "your Student Dashboard";
            }
            auth.showMessage(
                loginMessage,
                `Welcome, ${welcomeName}! Redirecting to ${destLabel}...`,
                "success"
            );

            setTimeout(() => {
                window.location.href = destination;
            }, 800);
        } catch (error) {
            console.error("Login error:", error);
            auth.showMessage(
                loginMessage,
                "Unable to connect to the server. Please try again.",
                "error"
            );
            setSubmitting(false);
        }
    });
}
