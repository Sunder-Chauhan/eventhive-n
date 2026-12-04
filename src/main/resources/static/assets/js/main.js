// EventHive Mobile Navigation, Navbar Auth State & Theme Toggle

const EVENTHIVE_USER_KEY = "eventhiveUser";
const EVENTHIVE_THEME_KEY = "eventhiveTheme";

const menuToggle = document.getElementById("menuToggle");
const navLinks = document.getElementById("navLinks");
const navButtons = document.querySelector(".nav-buttons");

function getStoredTheme() {
    try {
        return localStorage.getItem(EVENTHIVE_THEME_KEY) === "dark" ? "dark" : "light";
    } catch {
        return "light";
    }
}

function applyTheme(theme) {
    const isDark = theme === "dark";
    if (isDark) {
        document.documentElement.setAttribute("data-theme", "dark");
    } else {
        document.documentElement.removeAttribute("data-theme");
    }
    const toggleBtn = document.getElementById("themeToggleBtn");
    if (toggleBtn) {
        toggleBtn.innerHTML = isDark
            ? '<span class="theme-icon" aria-hidden="true">☀️</span><span>Light</span>'
            : '<span class="theme-icon" aria-hidden="true">🌙</span><span>Dark</span>';
        toggleBtn.setAttribute("aria-label", isDark ? "Switch to light mode" : "Switch to dark mode");
        toggleBtn.setAttribute("aria-pressed", isDark ? "true" : "false");
    }
}

function createThemeToggleButton() {
    const isDark = getStoredTheme() === "dark";
    const btn = document.createElement("button");
    btn.type = "button";
    btn.id = "themeToggleBtn";
    btn.className = "theme-toggle-btn";
    btn.innerHTML = isDark
        ? '<span class="theme-icon" aria-hidden="true">☀️</span><span>Light</span>'
        : '<span class="theme-icon" aria-hidden="true">🌙</span><span>Dark</span>';
    btn.setAttribute("aria-label", isDark ? "Switch to light mode" : "Switch to dark mode");
    btn.setAttribute("aria-pressed", isDark ? "true" : "false");

    btn.addEventListener("click", function () {
        const nextTheme = getStoredTheme() === "dark" ? "light" : "dark";
        localStorage.setItem(EVENTHIVE_THEME_KEY, nextTheme);
        applyTheme(nextTheme);
    });

    return btn;
}

applyTheme(getStoredTheme());

if (menuToggle && navLinks && navButtons) {
    menuToggle.addEventListener("click", function () {
        navLinks.classList.toggle("show");
        navButtons.classList.toggle("show");
    });

    document.querySelectorAll(".nav-links a").forEach(function (link) {
        link.addEventListener("click", function () {
            navLinks.classList.remove("show");
            navButtons.classList.remove("show");
        });
    });
}

function getStoredUser() {
    try {
        const raw = localStorage.getItem(EVENTHIVE_USER_KEY);
        if (!raw) return null;
        const user = JSON.parse(raw);
        return user && user.email ? user : null;
    } catch {
        localStorage.removeItem(EVENTHIVE_USER_KEY);
        return null;
    }
}

function renderLoggedOutButtons(container) {
    container.innerHTML = "";

    const loginLink = document.createElement("a");
    loginLink.href = "login.html";
    loginLink.className = "login-btn";
    loginLink.textContent = "Login";

    const signupLink = document.createElement("a");
    signupLink.href = "signup.html";
    signupLink.className = "signup-btn";
    signupLink.textContent = "Get Started";

    const path = window.location.pathname;
    if (path.endsWith("/login.html")) {
        loginLink.classList.add("active");
    } else if (path.endsWith("/signup.html")) {
        signupLink.classList.add("active");
    }

    container.append(loginLink, signupLink, createThemeToggleButton());
}

function renderLoggedInButtons(container, user) {
    container.innerHTML = "";

    const displayName = (user.fullName || user.email || "Member").trim();
    const initial = displayName.charAt(0).toUpperCase() || "U";

    const roleUpper = (user.role || "").toUpperCase();
    const isStudent = roleUpper === "STUDENT";
    const isAdmin = roleUpper === "ADMIN";
    const isOrganizer = roleUpper === "ORGANIZER";
    const hasPortal = isStudent || isAdmin || isOrganizer;
    const onDashboardPage =
        window.location.pathname.endsWith("/student-dashboard.html") ||
        window.location.pathname.endsWith("/admin-dashboard.html") ||
        window.location.pathname.endsWith("/organizer-dashboard.html");

    let dashboardHref = "student-dashboard.html";
    let dashboardLabel = "Dashboard";
    if (isAdmin) {
        dashboardHref = "admin-dashboard.html";
        dashboardLabel = "Admin Panel";
    } else if (isOrganizer) {
        dashboardHref = "organizer-dashboard.html";
        dashboardLabel = "Organizer Panel";
    }

    const pill = document.createElement(hasPortal ? "a" : "div");
    pill.className = "nav-user-pill";
    if (hasPortal) {
        pill.href = dashboardHref;
        pill.title = `Open ${dashboardLabel}`;
    } else {
        pill.title = user.email ? `Signed in as ${displayName} (${user.email})` : displayName;
    }

    const avatar = document.createElement("span");
    avatar.className = "nav-user-avatar";
    avatar.setAttribute("aria-hidden", "true");
    avatar.textContent = initial;

    const meta = document.createElement("span");
    meta.className = "nav-user-meta";

    const nameEl = document.createElement("span");
    nameEl.className = "nav-user-name";
    nameEl.textContent = displayName;
    meta.appendChild(nameEl);

    if (user.role) {
        const roleEl = document.createElement("span");
        roleEl.className = "nav-user-role";
        roleEl.textContent = user.role;
        meta.appendChild(roleEl);
    }

    pill.append(avatar, meta);

    const logoutButton = document.createElement("button");
    logoutButton.type = "button";
    logoutButton.className = "logout-btn";
    logoutButton.id = "navLogoutBtn";
    logoutButton.textContent = "Logout";

    logoutButton.addEventListener("click", function () {
        localStorage.removeItem(EVENTHIVE_USER_KEY);
        updateNavbarAuth();
        window.dispatchEvent(new CustomEvent("eventhive:auth-changed"));
    });

    if (hasPortal && !onDashboardPage) {
        const dashBtn = document.createElement("a");
        dashBtn.href = dashboardHref;
        dashBtn.className = "nav-dashboard-btn";
        dashBtn.textContent = dashboardLabel;
        container.append(dashBtn, pill, logoutButton, createThemeToggleButton());
    } else {
        container.append(pill, logoutButton, createThemeToggleButton());
    }
}

function syncStudentEventsBackLink(user) {
    const eventsHero = document.querySelector(".events-hero");
    if (!eventsHero) return;

    const existingLink = eventsHero.querySelector('[data-student-dashboard-back="true"]');
    const isStudent = user && (user.role || "").toUpperCase() === "STUDENT";

    if (isStudent) {
        if (!existingLink) {
            const backLink = document.createElement("a");
            backLink.href = "student-dashboard.html";
            backLink.className = "hero-dashboard-back-link";
            backLink.setAttribute("data-student-dashboard-back", "true");
            backLink.textContent = "← Back to Student Dashboard";
            eventsHero.appendChild(backLink);
        }
    } else if (existingLink) {
        existingLink.remove();
    }
}

function updateNavbarAuth() {
    const user = getStoredUser();
    syncStudentEventsBackLink(user);
    if (!navButtons) return;
    if (user) {
        renderLoggedInButtons(navButtons, user);
    } else {
        renderLoggedOutButtons(navButtons);
    }
}

window.addEventListener("eventhive:auth-changed", updateNavbarAuth);
window.addEventListener("storage", function (event) {
    if (event.key === EVENTHIVE_USER_KEY) {
        updateNavbarAuth();
    } else if (event.key === EVENTHIVE_THEME_KEY) {
        applyTheme(getStoredTheme());
    }
});

updateNavbarAuth();
