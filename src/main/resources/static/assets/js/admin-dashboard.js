// EventHive Admin Control Center Logic

(() => {
    const USER_STORAGE_KEY = "eventhiveUser";

    function getLoggedInUser() {
        try {
            const raw = localStorage.getItem(USER_STORAGE_KEY);
            return raw ? JSON.parse(raw) : null;
        } catch {
            return null;
        }
    }

    const currentUser = getLoggedInUser();
    if (!currentUser) {
        window.location.href = "/login.html";
        return;
    }

    if ((currentUser.role || "").toUpperCase() !== "ADMIN") {
        window.location.href =
            (currentUser.role || "").toUpperCase() === "STUDENT"
                ? "/student-dashboard.html"
                : "/events.html";
        return;
    }

    // Elements
    const adminWelcomeName = document.getElementById("adminWelcomeName");
    const adminBanner = document.getElementById("adminBanner");
    const kpiStudents = document.getElementById("kpiStudents");
    const kpiStudentsSub = document.getElementById("kpiStudentsSub");
    const kpiOrganizers = document.getElementById("kpiOrganizers");
    const kpiOrganizersSub = document.getElementById("kpiOrganizersSub");
    const kpiEvents = document.getElementById("kpiEvents");
    const kpiEventsSub = document.getElementById("kpiEventsSub");
    const kpiRegistrations = document.getElementById("kpiRegistrations");
    const kpiRegistrationsSub = document.getElementById("kpiRegistrationsSub");
    const kpiCancelled = document.getElementById("kpiCancelled");
    const kpiAdmins = document.getElementById("kpiAdmins");
    const badgeOrganizers = document.getElementById("badgeOrganizers");

    const adminTabs = document.querySelectorAll(".admin-tab");
    const adminPanels = document.querySelectorAll(".admin-panel");
    const jumpToAuditBtn = document.getElementById("jumpToAuditBtn");

    const categoryBreakdownBody = document.getElementById("categoryBreakdownBody");
    const recentActivityFeed = document.getElementById("recentActivityFeed");

    const createOrganizerForm = document.getElementById("createOrganizerForm");
    const assignOrganizerForm = document.getElementById("assignOrganizerForm");
    const assignEventSelect = document.getElementById("assignEventSelect");
    const assignOrganizerSelect = document.getElementById("assignOrganizerSelect");
    const organizersTableBody = document.getElementById("organizersTableBody");

    const auditSearchInput = document.getElementById("auditSearchInput");
    const auditRoleFilter = document.getElementById("auditRoleFilter");
    const auditTableBody = document.getElementById("auditTableBody");

    const adminCreateEventForm = document.getElementById("adminCreateEventForm");
    const adminEventsTableBody = document.getElementById("adminEventsTableBody");
    const adminRegistrationsBody = document.getElementById("adminRegistrationsBody");

    const studentSearchInput = document.getElementById("studentSearchInput");
    const studentsTableBody = document.getElementById("studentsTableBody");
    const createAdminForm = document.getElementById("createAdminForm");
    const adminsTableBody = document.getElementById("adminsTableBody");

    let overviewData = null;
    let organizersData = [];
    let studentsData = [];
    let eventsData = [];
    let registrationsData = [];
    let auditLogsData = [];
    let adminsData = [];
    let bannerTimer = null;

    adminWelcomeName.textContent = (currentUser.fullName || "Admin").split(" ")[0];

    function escapeHtml(text) {
        const div = document.createElement("div");
        div.textContent = text == null ? "" : String(text);
        return div.innerHTML;
    }

    function actorHeaders() {
        return {
            "Content-Type": "application/json",
            "X-Actor-Name": currentUser.fullName || "Platform Admin",
            "X-Actor-Email": currentUser.email || "",
            "X-Actor-Role": "ADMIN"
        };
    }

    function showBanner(message, type = "success") {
        adminBanner.textContent = message;
        adminBanner.className = `admin-banner ${type}`;
        adminBanner.hidden = false;
        if (bannerTimer) clearTimeout(bannerTimer);
        bannerTimer = setTimeout(() => {
            adminBanner.hidden = true;
        }, 5000);
    }

    function formatDateTime(iso) {
        if (!iso) return "—";
        const d = new Date(iso);
        if (Number.isNaN(d.getTime())) return "—";
        return d.toLocaleString("en-IN", {
            day: "numeric",
            month: "short",
            year: "numeric",
            hour: "2-digit",
            minute: "2-digit"
        });
    }

    function switchTab(targetName) {
        adminTabs.forEach((t) => {
            const match = t.getAttribute("data-tab") === targetName;
            t.classList.toggle("active", match);
            t.setAttribute("aria-selected", match ? "true" : "false");
        });
        adminPanels.forEach((p) => {
            const match = p.id === `tab-${targetName}`;
            p.classList.toggle("active", match);
            p.hidden = !match;
        });
    }

    function renderOverview() {
        if (!overviewData) return;

        kpiStudents.textContent = String(overviewData.totalStudents ?? 0);
        kpiStudentsSub.textContent = `${overviewData.activeStudents ?? 0} active`;
        kpiOrganizers.textContent = String(overviewData.totalOrganizers ?? 0);
        kpiOrganizersSub.textContent = `${overviewData.activeOrganizers ?? 0} active`;
        badgeOrganizers.textContent = String(overviewData.totalOrganizers ?? 0);

        kpiEvents.textContent = String(overviewData.totalEvents ?? 0);
        kpiEventsSub.textContent = `${overviewData.upcomingEvents ?? 0} upcoming • ${overviewData.ongoingEvents ?? 0} ongoing • ${overviewData.completedEvents ?? 0} completed`;

        kpiRegistrations.textContent = String(overviewData.totalRegistrations ?? 0);
        kpiRegistrationsSub.textContent = `${overviewData.totalParticipants ?? 0} participant • ${overviewData.totalAudience ?? 0} audience`;
        kpiCancelled.textContent = String(overviewData.cancelledRegistrations ?? 0);
        kpiAdmins.textContent = String(overviewData.totalAdmins ?? 0);

        const cats = overviewData.categoryBreakdown || [];
        if (cats.length === 0) {
            categoryBreakdownBody.innerHTML = `<tr><td colspan="3">No categories found.</td></tr>`;
        } else {
            categoryBreakdownBody.innerHTML = cats
                .map(
                    (c) => `
                    <tr>
                        <td><span class="status-pill upcoming">${escapeHtml(c.category)}</span></td>
                        <td><strong>${c.eventCount}</strong></td>
                        <td><strong>${c.registrationCount}</strong></td>
                    </tr>
                `
                )
                .join("");
        }

        const logs = overviewData.recentLogs || [];
        if (logs.length === 0) {
            recentActivityFeed.innerHTML = `<p class="muted-text">No activity recorded yet.</p>`;
        } else {
            recentActivityFeed.innerHTML = logs
                .map(
                    (log) => `
                    <div class="activity-item">
                        <div class="activity-item-top">
                            <div>
                                <span class="status-pill ${escapeHtml((log.actorRole || "admin").toLowerCase())}">${escapeHtml(log.actorRole)}</span>
                                <strong>${escapeHtml(log.actorName)}</strong>
                            </div>
                            <small>${escapeHtml(formatDateTime(log.createdAt))}</small>
                        </div>
                        <p><strong>${escapeHtml(log.action)}:</strong> ${escapeHtml(log.details || log.targetName || "")}</p>
                    </div>
                `
                )
                .join("");
        }
    }

    function renderOrganizers() {
        assignEventSelect.innerHTML = eventsData.length
            ? eventsData
                  .map((e) => `<option value="${e.id}">${escapeHtml(e.eventName)} (${escapeHtml(e.status)})</option>`)
                  .join("")
            : `<option value="">No events available</option>`;

        const activeOrgs = organizersData.filter((o) => o.active);
        assignOrganizerSelect.innerHTML = activeOrgs.length
            ? activeOrgs
                  .map((o) => `<option value="${o.id}">${escapeHtml(o.fullName)} (${escapeHtml(o.email)})</option>`)
                  .join("")
            : `<option value="">Create an active organizer first</option>`;

        if (organizersData.length === 0) {
            organizersTableBody.innerHTML = `<tr><td colspan="6">No organizer accounts yet. Create one above to get started.</td></tr>`;
            return;
        }

        organizersTableBody.innerHTML = organizersData
            .map((org) => {
                const assignedList =
                    org.assignedEvents && org.assignedEvents.length
                        ? org.assignedEvents.map((e) => escapeHtml(e.eventName)).join(", ")
                        : "None assigned";

                return `
                    <tr>
                        <td>
                            <div class="cell-title">${escapeHtml(org.fullName)}</div>
                            <div class="cell-sub">${escapeHtml(org.email)}</div>
                        </td>
                        <td>
                            <div>${escapeHtml(org.department || "—")}</div>
                            <div class="cell-sub">${escapeHtml(org.contactNumber || "No contact")}</div>
                        </td>
                        <td>
                            <div><strong>${org.assignedEventsCount}</strong> event(s)</div>
                            <div class="cell-sub">${assignedList}</div>
                        </td>
                        <td><strong>${org.changesCount}</strong> logged</td>
                        <td>
                            <span class="status-pill ${org.active ? "active" : "inactive"}">
                                ${org.active ? "Active" : "Deactivated"}
                            </span>
                        </td>
                        <td>
                            <div class="row-actions">
                                <button
                                    type="button"
                                    class="mini-btn"
                                    data-user-toggle="${org.id}"
                                    data-next-active="${!org.active}"
                                >
                                    ${org.active ? "Deactivate" : "Activate"}
                                </button>
                                <button
                                    type="button"
                                    class="mini-btn danger"
                                    data-user-delete="${org.id}"
                                    data-user-name="${escapeHtml(org.fullName)}"
                                >
                                    Remove
                                </button>
                            </div>
                        </td>
                    </tr>
                `;
            })
            .join("");
    }

    function renderAuditLogs() {
        const q = (auditSearchInput.value || "").trim().toLowerCase();
        const roleFilter = auditRoleFilter.value || "ALL";

        const filtered = auditLogsData.filter((log) => {
            if (roleFilter !== "ALL" && (log.actorRole || "").toUpperCase() !== roleFilter) {
                return false;
            }
            if (q) {
                const hay = [
                    log.actorName,
                    log.actorEmail,
                    log.actorRole,
                    log.action,
                    log.targetName,
                    log.details
                ]
                    .filter(Boolean)
                    .join(" ")
                    .toLowerCase();
                if (!hay.includes(q)) return false;
            }
            return true;
        });

        if (filtered.length === 0) {
            auditTableBody.innerHTML = `<tr><td colspan="5">No matching changes found.</td></tr>`;
            return;
        }

        auditTableBody.innerHTML = filtered
            .map(
                (log) => `
                <tr>
                    <td>${escapeHtml(formatDateTime(log.createdAt))}</td>
                    <td>
                        <div class="cell-title">${escapeHtml(log.actorName)}</div>
                        <div class="cell-sub">
                            <span class="status-pill ${escapeHtml((log.actorRole || "system").toLowerCase())}">${escapeHtml(log.actorRole)}</span>
                            ${log.actorEmail ? ` • ${escapeHtml(log.actorEmail)}` : ""}
                        </div>
                    </td>
                    <td><strong>${escapeHtml(log.action)}</strong></td>
                    <td>
                        <div class="cell-title">${escapeHtml(log.targetName || "—")}</div>
                        <div class="cell-sub">${escapeHtml(log.targetType || "")}</div>
                    </td>
                    <td>${escapeHtml(log.details || "—")}</td>
                </tr>
            `
            )
            .join("");
    }

    function renderEventsAndRegistrations() {
        if (eventsData.length === 0) {
            adminEventsTableBody.innerHTML = `<tr><td colspan="6">No events in database.</td></tr>`;
        } else {
            adminEventsTableBody.innerHTML = eventsData
                .map((ev) => {
                    const orgOptions = organizersData
                        .filter((o) => o.active)
                        .map(
                            (o) =>
                                `<option value="${o.id}" ${Number(ev.assignedOrganizerId) === Number(o.id) ? "selected" : ""}>${escapeHtml(o.fullName)}</option>`
                        )
                        .join("");

                    return `
                        <tr>
                            <td>
                                <div class="cell-title">${escapeHtml(ev.eventName)}</div>
                                <div class="cell-sub"><a href="/event-details.html?id=${ev.id}" target="_blank">View Details ↗</a></div>
                            </td>
                            <td>
                                <div><span class="status-pill upcoming">${escapeHtml(ev.category)}</span></div>
                                <div class="cell-sub"><span class="status-pill ${escapeHtml((ev.status || "upcoming").toLowerCase())}">${escapeHtml(ev.status)}</span></div>
                            </td>
                            <td>
                                <div>${escapeHtml(formatDateTime(ev.startDateTime))}</div>
                                <div class="cell-sub">${escapeHtml(ev.venue || "Campus")}</div>
                            </td>
                            <td>
                                <div class="cell-title">${escapeHtml(ev.assignedOrganizerName || ev.organizerName || "Unassigned")}</div>
                                ${
                                    organizersData.length
                                        ? `<select class="inline-assign-select" data-assign-event="${ev.id}">
                                            <option value="">Reassign organizer...</option>
                                            ${orgOptions}
                                           </select>`
                                        : ""
                                }
                            </td>
                            <td>
                                <div><strong>${ev.confirmedCount || 0} / ${ev.maxCapacity || 0}</strong></div>
                                <div class="cell-sub">${ev.participantCount || 0} Part • ${ev.audienceCount || 0} Aud</div>
                            </td>
                            <td>
                                <button
                                    type="button"
                                    class="mini-btn danger"
                                    data-delete-event="${ev.id}"
                                    data-event-name="${escapeHtml(ev.eventName)}"
                                >
                                    Delete
                                </button>
                            </td>
                        </tr>
                    `;
                })
                .join("");
        }

        if (registrationsData.length === 0) {
            adminRegistrationsBody.innerHTML = `<tr><td colspan="5">No student registrations yet.</td></tr>`;
        } else {
            adminRegistrationsBody.innerHTML = registrationsData
                .map(
                    (reg) => `
                    <tr>
                        <td>
                            <div class="cell-title">${escapeHtml(reg.studentName)}</div>
                            <div class="cell-sub">${escapeHtml(reg.studentEmail)}${reg.rollNumber ? ` • ${escapeHtml(reg.rollNumber)}` : ""}</div>
                        </td>
                        <td>
                            <div class="cell-title">${escapeHtml(reg.eventName)}</div>
                            <div class="cell-sub">${escapeHtml(reg.category || "")}</div>
                        </td>
                        <td><span class="status-pill ${reg.registrationType === "PARTICIPANT" ? "participant" : "audience"}">${escapeHtml(reg.registrationType)}</span></td>
                        <td><span class="status-pill ${reg.status === "CONFIRMED" ? "confirmed" : "cancelled"}">${escapeHtml(reg.status)}</span></td>
                        <td>${escapeHtml(formatDateTime(reg.registeredAt))}</td>
                    </tr>
                `
                )
                .join("");
        }
    }

    function renderStudentsAndAdmins() {
        const q = (studentSearchInput.value || "").trim().toLowerCase();
        const filteredStudents = studentsData.filter((s) => {
            if (!q) return true;
            return [s.fullName, s.email, s.rollNumber, s.department]
                .filter(Boolean)
                .join(" ")
                .toLowerCase()
                .includes(q);
        });

        if (filteredStudents.length === 0) {
            studentsTableBody.innerHTML = `<tr><td colspan="5">No students found.</td></tr>`;
        } else {
            studentsTableBody.innerHTML = filteredStudents
                .map(
                    (s) => `
                    <tr>
                        <td>
                            <div class="cell-title">${escapeHtml(s.fullName)}</div>
                            <div class="cell-sub">${escapeHtml(s.email)}</div>
                        </td>
                        <td>
                            <div>${escapeHtml(s.rollNumber || "No Roll No")} ${s.department ? `• ${escapeHtml(s.department)}` : ""}</div>
                            <div class="cell-sub">${escapeHtml(s.yearSemester || "")} ${s.contactNumber ? `• ${escapeHtml(s.contactNumber)}` : ""}</div>
                        </td>
                        <td>
                            <div><strong>${s.confirmedRegistrations}</strong> confirmed</div>
                            <div class="cell-sub">${s.participantCount} Participant • ${s.audienceCount} Audience</div>
                        </td>
                        <td>
                            <span class="status-pill ${s.active ? "active" : "inactive"}">
                                ${s.active ? "Active" : "Deactivated"}
                            </span>
                        </td>
                        <td>
                            <div class="row-actions">
                                <button
                                    type="button"
                                    class="mini-btn"
                                    data-user-toggle="${s.id}"
                                    data-next-active="${!s.active}"
                                >
                                    ${s.active ? "Deactivate" : "Activate"}
                                </button>
                                <button
                                    type="button"
                                    class="mini-btn danger"
                                    data-user-delete="${s.id}"
                                    data-user-name="${escapeHtml(s.fullName)}"
                                >
                                    Remove
                                </button>
                            </div>
                        </td>
                    </tr>
                `
                )
                .join("");
        }

        adminsTableBody.innerHTML = adminsData.length
            ? adminsData
                  .map(
                      (a) => `
                    <tr>
                        <td class="cell-title">${escapeHtml(a.fullName)}</td>
                        <td>${escapeHtml(a.email)}</td>
                        <td><span class="status-pill ${a.active ? "active" : "inactive"}">${a.active ? "Active" : "Inactive"}</span></td>
                        <td>${escapeHtml(formatDateTime(a.lastLoginAt))}</td>
                    </tr>
                `
                  )
                  .join("")
            : `<tr><td colspan="4">No admins found.</td></tr>`;
    }

    async function loadAllAdminData() {
        try {
            const [ovRes, orgRes, stuRes, evRes, regRes, auditRes, admRes] = await Promise.all([
                fetch("/api/admin/overview"),
                fetch("/api/admin/organizers"),
                fetch("/api/admin/students"),
                fetch("/api/admin/events"),
                fetch("/api/admin/registrations"),
                fetch("/api/admin/audit-logs"),
                fetch("/api/admin/admins")
            ]);

            overviewData = ovRes.ok ? await ovRes.json() : null;
            organizersData = orgRes.ok ? await orgRes.json() : [];
            studentsData = stuRes.ok ? await stuRes.json() : [];
            eventsData = evRes.ok ? await evRes.json() : [];
            registrationsData = regRes.ok ? await regRes.json() : [];
            auditLogsData = auditRes.ok ? await auditRes.json() : [];
            adminsData = admRes.ok ? await admRes.json() : [];

            renderOverview();
            renderOrganizers();
            renderAuditLogs();
            renderEventsAndRegistrations();
            renderStudentsAndAdmins();
        } catch (error) {
            console.error("Admin dashboard load error:", error);
            showBanner("Unable to load admin data. Check server connection.", "error");
        }
    }

    // Tab Navigation
    adminTabs.forEach((tab) => {
        tab.addEventListener("click", () => switchTab(tab.getAttribute("data-tab")));
    });

    if (jumpToAuditBtn) {
        jumpToAuditBtn.addEventListener("click", () => switchTab("audit"));
    }

    // Create Organizer
    createOrganizerForm.addEventListener("submit", async (event) => {
        event.preventDefault();
        try {
            const response = await fetch("/api/admin/organizers", {
                method: "POST",
                headers: actorHeaders(),
                body: JSON.stringify({
                    fullName: document.getElementById("orgFullName").value.trim(),
                    email: document.getElementById("orgEmail").value.trim(),
                    password: document.getElementById("orgPassword").value,
                    department: document.getElementById("orgDepartment").value.trim(),
                    contactNumber: document.getElementById("orgContact").value.trim()
                })
            });
            const data = await response.json().catch(() => ({}));
            if (!response.ok) {
                showBanner(data.message || "Failed to create organizer.", "error");
                return;
            }
            createOrganizerForm.reset();
            showBanner(data.message || "Organizer created!", "success");
            await loadAllAdminData();
        } catch {
            showBanner("Server error creating organizer.", "error");
        }
    });

    // Assign Organizer to Event
    assignOrganizerForm.addEventListener("submit", async (event) => {
        event.preventDefault();
        const eventId = assignEventSelect.value;
        const organizerId = assignOrganizerSelect.value;
        if (!eventId || !organizerId) {
            showBanner("Select both an event and an organizer.", "error");
            return;
        }
        await assignOrganizer(eventId, organizerId);
    });

    async function assignOrganizer(eventId, organizerId) {
        try {
            const response = await fetch(`/api/admin/events/${eventId}/assign-organizer`, {
                method: "POST",
                headers: actorHeaders(),
                body: JSON.stringify({ organizerId: Number(organizerId) })
            });
            const data = await response.json().catch(() => ({}));
            if (!response.ok) {
                showBanner(data.message || "Failed to assign organizer.", "error");
                return;
            }
            showBanner(data.message || "Organizer assigned!", "success");
            await loadAllAdminData();
        } catch {
            showBanner("Server error assigning organizer.", "error");
        }
    }

    // Create Event as Admin
    adminCreateEventForm.addEventListener("submit", async (event) => {
        event.preventDefault();
        try {
            const response = await fetch("/api/admin/events", {
                method: "POST",
                headers: actorHeaders(),
                body: JSON.stringify({
                    eventName: document.getElementById("evName").value.trim(),
                    category: document.getElementById("evCategory").value,
                    venue: document.getElementById("evVenue").value.trim(),
                    startDateTime: document.getElementById("evStart").value,
                    endDateTime: document.getElementById("evEnd").value,
                    maxCapacity: Number(document.getElementById("evCapacity").value || 100),
                    organizerName: document.getElementById("evOrganizer").value.trim(),
                    description: document.getElementById("evDesc").value.trim()
                })
            });
            const data = await response.json().catch(() => ({}));
            if (!response.ok) {
                showBanner(data.message || "Unable to create event.", "error");
                return;
            }
            adminCreateEventForm.reset();
            showBanner(`Published event "${data.eventName}"!`, "success");
            await loadAllAdminData();
        } catch {
            showBanner("Server error creating event.", "error");
        }
    });

    // Create Admin
    createAdminForm.addEventListener("submit", async (event) => {
        event.preventDefault();
        try {
            const response = await fetch("/api/admin/admins", {
                method: "POST",
                headers: actorHeaders(),
                body: JSON.stringify({
                    fullName: document.getElementById("newAdminName").value.trim(),
                    email: document.getElementById("newAdminEmail").value.trim(),
                    password: document.getElementById("newAdminPassword").value
                })
            });
            const data = await response.json().catch(() => ({}));
            if (!response.ok) {
                showBanner(data.message || "Unable to add admin.", "error");
                return;
            }
            createAdminForm.reset();
            showBanner(data.message || "Admin added!", "success");
            await loadAllAdminData();
        } catch {
            showBanner("Server error adding admin.", "error");
        }
    });

    // Delegated User & Event Actions
    document.querySelector(".admin-workspace").addEventListener("click", async (event) => {
        const toggleBtn = event.target.closest("button[data-user-toggle]");
        if (toggleBtn) {
            const userId = toggleBtn.getAttribute("data-user-toggle");
            const active = toggleBtn.getAttribute("data-next-active") === "true";
            const res = await fetch(`/api/admin/users/${userId}/status`, {
                method: "PATCH",
                headers: actorHeaders(),
                body: JSON.stringify({ active })
            });
            const data = await res.json().catch(() => ({}));
            showBanner(data.message || "Updated status.", res.ok ? "success" : "error");
            await loadAllAdminData();
            return;
        }

        const deleteUserBtn = event.target.closest("button[data-user-delete]");
        if (deleteUserBtn) {
            const userId = deleteUserBtn.getAttribute("data-user-delete");
            const name = deleteUserBtn.getAttribute("data-user-name");
            if (!confirm(`Remove account for ${name}?`)) return;
            const res = await fetch(`/api/admin/users/${userId}`, {
                method: "DELETE",
                headers: actorHeaders()
            });
            const data = await res.json().catch(() => ({}));
            showBanner(data.message || "Removed user.", res.ok ? "success" : "error");
            await loadAllAdminData();
            return;
        }

        const deleteEventBtn = event.target.closest("button[data-delete-event]");
        if (deleteEventBtn) {
            const eventId = deleteEventBtn.getAttribute("data-delete-event");
            const eventName = deleteEventBtn.getAttribute("data-event-name");
            if (!confirm(`Delete event "${eventName}"?`)) return;
            const res = await fetch(`/api/admin/events/${eventId}`, {
                method: "DELETE",
                headers: actorHeaders()
            });
            const data = await res.json().catch(() => ({}));
            showBanner(data.message || "Event deleted.", res.ok ? "success" : "error");
            await loadAllAdminData();
        }
    });

    adminEventsTableBody.addEventListener("change", async (event) => {
        const select = event.target.closest("select[data-assign-event]");
        if (!select || !select.value) return;
        await assignOrganizer(select.getAttribute("data-assign-event"), select.value);
    });

    auditSearchInput.addEventListener("input", renderAuditLogs);
    auditRoleFilter.addEventListener("change", renderAuditLogs);
    studentSearchInput.addEventListener("input", renderStudentsAndAdmins);

    window.addEventListener("eventhive:auth-changed", () => {
        const user = getLoggedInUser();
        if (!user || (user.role || "").toUpperCase() !== "ADMIN") {
            window.location.href = "/login.html";
        }
    });

    loadAllAdminData();
})();
