// EventHive Signup Page Logic

const auth = window.EventHiveAuth;

const signupForm = document.getElementById("signupForm");
const fullNameInput = document.getElementById("fullName");
const emailInput = document.getElementById("email");
const passwordInput = document.getElementById("password");
const confirmPasswordInput = document.getElementById("confirmPassword");
const signupSubmitBtn = document.getElementById("signupSubmitBtn");
const signupMessage = document.getElementById("signupMessage");
const sessionNotice = document.getElementById("sessionNotice");
const sessionUserText = document.getElementById("sessionUserText");
const logoutBtn = document.getElementById("logoutBtn");

function setSubmitting(isSubmitting) {
    signupSubmitBtn.disabled = isSubmitting;
    signupSubmitBtn.innerHTML = isSubmitting
        ? "Creating Account..."
        : "Create Account <span>→</span>";
}

auth.initPasswordToggles();
auth.initSessionNotice({
    noticeEl: sessionNotice,
    textEl: sessionUserText,
    logoutBtn,
    messageEl: signupMessage
});

if (signupForm) {
    signupForm.addEventListener("submit", async (event) => {
        event.preventDefault();
        auth.clearMessage(signupMessage);

        const fullName = fullNameInput.value.trim();
        const email = emailInput.value.trim();
        const selectedRoleEl = signupForm.querySelector('input[name="role"]:checked');
        const role = selectedRoleEl ? selectedRoleEl.value : "";
        const password = passwordInput.value;
        const confirmPassword = confirmPasswordInput.value;

        if (fullName.length < 2) {
            auth.showMessage(
                signupMessage,
                "Please enter your full name (at least 2 characters).",
                "error"
            );
            fullNameInput.focus();
            return;
        }

        if (!email) {
            auth.showMessage(signupMessage, "Please enter your email address.", "error");
            emailInput.focus();
            return;
        }

        if (!auth.isValidEmail(email)) {
            auth.showMessage(signupMessage, "Please enter a valid email address.", "error");
            emailInput.focus();
            return;
        }

        if (role !== "STUDENT" && role !== "ORGANIZER") {
            auth.showMessage(signupMessage, "Please select an account role.", "error");
            return;
        }

        if (password.length < 6) {
            auth.showMessage(
                signupMessage,
                "Password must be at least 6 characters long.",
                "error"
            );
            passwordInput.focus();
            return;
        }

        if (password !== confirmPassword) {
            auth.showMessage(
                signupMessage,
                "Passwords do not match. Please re-enter them.",
                "error"
            );
            confirmPasswordInput.focus();
            return;
        }

        setSubmitting(true);

        try {
            const response = await fetch("/api/users/register", {
                method: "POST",
                headers: {
                    "Content-Type": "application/json"
                },
                body: JSON.stringify({
                    fullName,
                    email,
                    password,
                    role
                })
            });

            const data = await response.json().catch(() => ({}));

            if (!response.ok) {
                auth.showMessage(
                    signupMessage,
                    data.message || "Unable to create account. Please try again.",
                    "error"
                );
                setSubmitting(false);
                return;
            }

            auth.saveUserSession(data);
            window.dispatchEvent(new CustomEvent("eventhive:auth-changed"));

            const displayName = data.fullName || fullName;
            const roleUpper = (data.role || "").toUpperCase();
            let destination = "/events.html";
            let destLabel = "events";
            if (roleUpper === "ORGANIZER") {
                destination = "/organizer-dashboard.html";
                destLabel = "your Organizer Dashboard";
            } else if (roleUpper === "STUDENT") {
                destination = "/student-dashboard.html";
                destLabel = "your Student Dashboard";
            }
            auth.showMessage(
                signupMessage,
                `Account created! Welcome to EventHive, ${displayName}. Redirecting to ${destLabel}...`,
                "success"
            );

            setTimeout(() => {
                window.location.href = destination;
            }, 900);
        } catch (error) {
            console.error("Signup error:", error);
            auth.showMessage(
                signupMessage,
                "Unable to connect to the server. Please try again.",
                "error"
            );
            setSubmitting(false);
        }
    });
}
