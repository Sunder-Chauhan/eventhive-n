// EventHive Organizer Dashboard Logic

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
    if (!currentUser || !currentUser.id) {
        window.location.href = "/login.html";
        return;
    }

    const roleUpper = (currentUser.role || "").toUpperCase();
    if (roleUpper !== "ORGANIZER") {
        if (roleUpper === "ADMIN") {
            window.location.href = "/admin-dashboard.html";
        } else if (roleUpper === "STUDENT") {
            window.location.href = "/student-dashboard.html";
        } else {
            window.location.href = "/events.html";
        }
        return;
    }

    // Elements
    const orgWelcomeName = document.getElementById("orgWelcomeName");
    const orgSubtitle = document.getElementById("orgSubtitle");
    const statAssignedEvents = document.getElementById("statAssignedEvents");
    const statPerformances = document.getElementById("statPerformances");
    const statPendingRequests = document.getElementById("statPendingRequests");
    const statApprovedRequests = document.getElementById("statApprovedRequests");
    const pendingTabBadge = document.getElementById("pendingTabBadge");
    const orgBanner = document.getElementById("orgBanner");

    const orgTabs = document.querySelectorAll(".org-tab");
    const orgPanels = document.querySelectorAll(".org-panel");

    const requestSearchInput = document.getElementById("requestSearchInput");
    const requestEventFilter = document.getElementById("requestEventFilter");
    const requestStatusPills = document.querySelectorAll("#requestStatusPills .filter-pill");
    const requestsTableBody = document.getElementById("requestsTableBody");

    const createPerformanceForm = document.getElementById("createPerformanceForm");
    const perfEventId = document.getElementById("perfEventId");
    const perfType = document.getElementById("perfType");
    const perfMinTeam = document.getElementById("perfMinTeam");
    const perfMaxTeam = document.getElementById("perfMaxTeam");
    const performancesList = document.getElementById("performancesList");

    const assignedEventsGrid = document.getElementById("assignedEventsGrid");

    const eventRegFilterPills = document.querySelectorAll("#eventRegFilterPills .filter-pill");
    const eventRegistrationsBody = document.getElementById("eventRegistrationsBody");

    const editEventModal = document.getElementById("editEventModal");
    const editEventForm = document.getElementById("editEventForm");
    const closeEditModalBtn = document.getElementById("closeEditModalBtn");
    const cancelEditModalBtn = document.getElementById("cancelEditModalBtn");

    let dashboardData = null;
    let currentReqStatus = "ALL";
    let currentEvRegFilter = "ALL";
    let bannerTimer = null;

    orgWelcomeName.textContent = (currentUser.fullName || "Organizer").split(" ")[0];

    function escapeHtml(text) {
        const div = document.createElement("div");
        div.textContent = text == null ? "" : String(text);
        return div.innerHTML;
    }

    function showBanner(message, type = "success") {
        orgBanner.textContent = message;
        orgBanner.className = `org-banner ${type}`;
        orgBanner.hidden = false;
        if (bannerTimer) clearTimeout(bannerTimer);
        bannerTimer = setTimeout(() => {
            orgBanner.hidden = true;
        }, 5000);
    }

    function formatDateTime(iso) {
        if (!iso) return "TBA";
        const d = new Date(iso);
        if (Number.isNaN(d.getTime())) return "TBA";
        return d.toLocaleString("en-IN", {
            day: "numeric",
            month: "short",
            year: "numeric",
            hour: "2-digit",
            minute: "2-digit"
        });
    }

    function toInputDateTime(iso) {
        if (!iso) return "";
        return String(iso).slice(0, 16);
    }

    function switchTab(target) {
        orgTabs.forEach((t) => {
            const active = t.getAttribute("data-tab") === target;
            t.classList.toggle("active", active);
            t.setAttribute("aria-selected", active ? "true" : "false");
        });
        orgPanels.forEach((p) => {
            const active = p.id === `tab-${target}`;
            p.classList.toggle("active", active);
            p.hidden = !active;
        });
    }

    function renderOverviewStats() {
        const stats = dashboardData.stats || {};
        const orgInfo = dashboardData.organizer || {};

        if (orgInfo.department) {
            orgSubtitle.textContent = `${orgInfo.department} — Create performances, allow or delete student requests, and manage your assigned events.`;
        }

        statAssignedEvents.textContent = String(stats.assignedEventsCount ?? 0);
        statPerformances.textContent = String(stats.performancesCount ?? 0);
        statPendingRequests.textContent = String(stats.pendingRequestsCount ?? 0);
        statApprovedRequests.textContent = String(stats.approvedRequestsCount ?? 0);
        pendingTabBadge.textContent = String(stats.pendingRequestsCount ?? 0);
    }

    function populateEventSelects() {
        const events = dashboardData.assignedEvents || [];

        const selectedFilter = requestEventFilter.value || "ALL";
        requestEventFilter.innerHTML = `<option value="ALL">All Assigned Events</option>`;
        events.forEach((ev) => {
            const opt = document.createElement("option");
            opt.value = String(ev.id);
            opt.textContent = ev.eventName;
            requestEventFilter.appendChild(opt);
        });
        if ([...requestEventFilter.options].some((o) => o.value === selectedFilter)) {
            requestEventFilter.value = selectedFilter;
        }

        perfEventId.innerHTML = events.length
            ? events
                  .map((ev) => `<option value="${ev.id}">${escapeHtml(ev.eventName)} (${escapeHtml(ev.status)})</option>`)
                  .join("")
            : `<option value="">No assigned events yet</option>`;
    }

    function renderRequests() {
        const requests = dashboardData.participationRequests || [];
        const q = (requestSearchInput.value || "").trim().toLowerCase();
        const eventFilter = requestEventFilter.value || "ALL";

        const filtered = requests.filter((req) => {
            if (currentReqStatus !== "ALL" && (req.status || "").toUpperCase() !== currentReqStatus) {
                return false;
            }
            if (eventFilter !== "ALL" && String(req.eventId) !== eventFilter) {
                return false;
            }
            if (q) {
                const hay = [
                    req.studentName,
                    req.studentEmail,
                    req.rollNumber,
                    req.department,
                    req.activityName,
                    req.eventName,
                    req.notes
                ]
                    .filter(Boolean)
                    .join(" ")
                    .toLowerCase();
                if (!hay.includes(q)) return false;
            }
            return true;
        });

        if (filtered.length === 0) {
            requestsTableBody.innerHTML = `<tr><td colspan="6">No participation requests match this filter.</td></tr>`;
            return;
        }

        requestsTableBody.innerHTML = filtered
            .map((req) => {
                const st = (req.status || "PENDING").toLowerCase();
                const modeClass = (req.participationMode || "SOLO").toLowerCase();
                const isApproved = req.status === "APPROVED";
                const isRejected = req.status === "REJECTED";

                return `
                    <tr>
                        <td>
                            <div class="cell-title">${escapeHtml(req.studentName)}</div>
                            <div class="cell-sub">${escapeHtml(req.studentEmail)}</div>
                            <div class="cell-sub">${escapeHtml(req.rollNumber || "")} ${req.department ? `• ${escapeHtml(req.department)}` : ""}</div>
                        </td>
                        <td>
                            <div class="cell-title">${escapeHtml(req.activityName)}</div>
                            <div class="cell-sub">${escapeHtml(req.eventName)}</div>
                        </td>
                        <td>
                            <span class="status-pill ${escapeHtml(modeClass)}">${escapeHtml(req.participationMode)}</span>
                            ${req.notes ? `<div class="notes-box">${escapeHtml(req.notes)}</div>` : ""}
                        </td>
                        <td>
                            <span class="status-pill ${escapeHtml(st)}">${escapeHtml(req.status)}</span>
                        </td>
                        <td>${escapeHtml(formatDateTime(req.registeredAt))}</td>
                        <td>
                            <div class="row-actions">
                                ${
                                    !isApproved
                                        ? `<button type="button" class="action-btn allow" data-req-allow="${req.id}">Allow</button>`
                                        : ""
                                }
                                ${
                                    !isRejected && req.status !== "CANCELLED"
                                        ? `<button type="button" class="action-btn reject" data-req-reject="${req.id}">Reject</button>`
                                        : ""
                                }
                                <button
                                    type="button"
                                    class="action-btn delete"
                                    data-req-delete="${req.id}"
                                    data-req-student="${escapeHtml(req.studentName)}"
                                >
                                    Delete
                                </button>
                            </div>
                        </td>
                    </tr>
                `;
            })
            .join("");
    }

    function renderPerformances() {
        const performances = dashboardData.performances || [];
        if (performances.length === 0) {
            performancesList.innerHTML = `<p class="muted-text">No performances created yet. Use the form on the left to add performances to your assigned events.</p>`;
            return;
        }

        performancesList.innerHTML = performances
            .map((perf) => {
                const isOpen = (perf.status || "OPEN").toUpperCase() === "OPEN";
                const nextStatus = isOpen ? "CLOSED" : "OPEN";
                const typeClass = (perf.participationType || "SOLO").toLowerCase();
                const statusClass = isOpen ? "open" : "closed";

                return `
                    <article class="perf-card">
                        <div class="perf-card-top">
                            <div>
                                <span class="perf-event-tag">${escapeHtml(perf.eventName)}</span>
                                <h3>${escapeHtml(perf.name)}</h3>
                            </div>
                            <div class="perf-badges">
                                <span class="status-pill ${escapeHtml(typeClass)}">${escapeHtml(perf.participationType)}</span>
                                <span class="status-pill ${escapeHtml(statusClass)}">${escapeHtml(perf.status)}</span>
                            </div>
                        </div>

                        <p class="perf-desc">${escapeHtml(perf.description)}</p>

                        <div class="perf-meta-row">
                            <span>Allowed: ${perf.approvedCount || 0} / ${perf.maxCapacity}</span>
                            <span>Pending: ${perf.pendingCount || 0}</span>
                            <span>Team Size: ${perf.minTeamSize}–${perf.maxTeamSize}</span>
                            ${perf.eligibilityCriteria ? `<span>Rule: ${escapeHtml(perf.eligibilityCriteria)}</span>` : ""}
                        </div>

                        <div class="perf-actions">
                            <button
                                type="button"
                                class="mini-btn"
                                data-perf-toggle="${perf.id}"
                                data-next-status="${nextStatus}"
                            >
                                ${isOpen ? "Close Entries" : "Reopen Entries"}
                            </button>
                            <button
                                type="button"
                                class="action-btn delete"
                                data-perf-delete="${perf.id}"
                                data-perf-name="${escapeHtml(perf.name)}"
                            >
                                Delete Performance
                            </button>
                        </div>
                    </article>
                `;
            })
            .join("");
    }

    function renderAssignedEvents() {
        const events = dashboardData.assignedEvents || [];
        if (events.length === 0) {
            assignedEventsGrid.innerHTML = `
                <div class="panel-card">
                    <p class="muted-text">No events are currently assigned to your organizer account. Ask an Admin to assign an event to you from the Admin Control Center.</p>
                </div>
            `;
            return;
        }

        assignedEventsGrid.innerHTML = events
            .map((ev) => {
                const perfCount = (dashboardData.performances || []).filter((p) => Number(p.eventId) === Number(ev.id)).length;
                return `
                    <article class="assigned-event-card">
                        <img src="${escapeHtml(ev.imageUrl || "/assets/images/events/farewell-banner.svg")}" alt="${escapeHtml(ev.eventName)}">
                        <div class="assigned-event-body">
                            <div class="perf-badges">
                                <span class="status-pill upcoming">${escapeHtml(ev.category)}</span>
                                <span class="status-pill ${escapeHtml((ev.status || "upcoming").toLowerCase())}">${escapeHtml(ev.status)}</span>
                            </div>
                            <h3>${escapeHtml(ev.eventName)}</h3>
                            <p class="perf-desc">${escapeHtml(ev.description || "")}</p>

                            <div class="assigned-event-meta">
                                <span><strong>Starts:</strong> ${escapeHtml(formatDateTime(ev.startDateTime))}</span>
                                <span><strong>Venue:</strong> ${escapeHtml(ev.venue || "Campus")}</span>
                                <span><strong>Performances:</strong> ${perfCount}</span>
                                <span><strong>Registrations:</strong> ${ev.confirmedCount || 0} / ${ev.maxCapacity || 0}</span>
                            </div>

                            <div class="assigned-event-actions">
                                <a href="/event-details.html?id=${ev.id}" class="dash-link">View Event Page →</a>
                                <button type="button" class="mini-btn" data-edit-event="${ev.id}">Edit Event</button>
                            </div>
                        </div>
                    </article>
                `;
            })
            .join("");
    }

    function renderEventRegistrations() {
        const regs = dashboardData.eventRegistrations || [];
        const filtered = regs.filter((r) => {
            if (currentEvRegFilter === "ALL") return true;
            return (r.registrationType || "").toUpperCase() === currentEvRegFilter;
        });

        if (filtered.length === 0) {
            eventRegistrationsBody.innerHTML = `<tr><td colspan="6">No event registrations found.</td></tr>`;
            return;
        }

        eventRegistrationsBody.innerHTML = filtered
            .map(
                (reg) => `
                <tr>
                    <td>
                        <div class="cell-title">${escapeHtml(reg.studentName)}</div>
                        <div class="cell-sub">${escapeHtml(reg.studentEmail)}${reg.rollNumber ? ` • ${escapeHtml(reg.rollNumber)}` : ""}</div>
                    </td>
                    <td>${escapeHtml(reg.eventName)}</td>
                    <td><span class="status-pill ${reg.registrationType === "PARTICIPANT" ? "participant" : "audience"}">${escapeHtml(reg.registrationType)}</span></td>
                    <td><span class="status-pill ${reg.status === "CONFIRMED" ? "confirmed" : "cancelled"}">${escapeHtml(reg.status)}</span></td>
                    <td>${escapeHtml(formatDateTime(reg.registeredAt))}</td>
                    <td>
                        <button
                            type="button"
                            class="action-btn delete"
                            data-evreg-delete="${reg.id}"
                            data-evreg-student="${escapeHtml(reg.studentName)}"
                        >
                            Delete
                        </button>
                    </td>
                </tr>
            `
            )
            .join("");
    }

    async function loadDashboard() {
        try {
            const response = await fetch(`/api/organizer/${currentUser.id}/dashboard`);
            const data = await response.json().catch(() => ({}));
            if (!response.ok) {
                showBanner(data.message || "Unable to load organizer dashboard.", "error");
                return;
            }
            dashboardData = data;
            renderOverviewStats();
            populateEventSelects();
            renderRequests();
            renderPerformances();
            renderAssignedEvents();
            renderEventRegistrations();
        } catch (error) {
            console.error("Organizer dashboard error:", error);
            showBanner("Unable to connect to the server.", "error");
        }
    }

    // Event Listeners
    orgTabs.forEach((tab) => {
        tab.addEventListener("click", () => switchTab(tab.getAttribute("data-tab")));
    });

    requestSearchInput.addEventListener("input", renderRequests);
    requestEventFilter.addEventListener("change", renderRequests);

    requestStatusPills.forEach((pill) => {
        pill.addEventListener("click", () => {
            currentReqStatus = pill.getAttribute("data-req-status") || "ALL";
            requestStatusPills.forEach((p) => p.classList.toggle("active", p === pill));
            renderRequests();
        });
    });

    eventRegFilterPills.forEach((pill) => {
        pill.addEventListener("click", () => {
            currentEvRegFilter = pill.getAttribute("data-evreg-filter") || "ALL";
            eventRegFilterPills.forEach((p) => p.classList.toggle("active", p === pill));
            renderEventRegistrations();
        });
    });

    perfType.addEventListener("change", () => {
        if (perfType.value === "SOLO") {
            perfMinTeam.value = "1";
            perfMaxTeam.value = "1";
        } else if (Number(perfMaxTeam.value) < 2) {
            perfMinTeam.value = perfType.value === "GROUP" ? "2" : "1";
            perfMaxTeam.value = "6";
        }
    });

    createPerformanceForm.addEventListener("submit", async (event) => {
        event.preventDefault();
        if (!perfEventId.value) {
            showBanner("You need an assigned event before creating performances.", "error");
            return;
        }

        try {
            const response = await fetch(`/api/organizer/${currentUser.id}/performances`, {
                method: "POST",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({
                    eventId: Number(perfEventId.value),
                    name: document.getElementById("perfName").value.trim(),
                    description: document.getElementById("perfDescription").value.trim(),
                    participationType: perfType.value,
                    maxCapacity: Number(document.getElementById("perfCapacity").value || 25),
                    minTeamSize: Number(perfMinTeam.value || 1),
                    maxTeamSize: Number(perfMaxTeam.value || 1),
                    eligibilityCriteria: document.getElementById("perfEligibility").value.trim()
                })
            });

            const data = await response.json().catch(() => ({}));
            if (!response.ok) {
                showBanner(data.message || "Failed to create performance.", "error");
                return;
            }

            createPerformanceForm.reset();
            showBanner(data.message || "Performance created!", "success");
            await loadDashboard();
        } catch {
            showBanner("Server error creating performance.", "error");
        }
    });

    document.querySelector(".org-workspace").addEventListener("click", async (event) => {
        const allowBtn = event.target.closest("button[data-req-allow]");
        if (allowBtn) {
            const reqId = allowBtn.getAttribute("data-req-allow");
            await handleDecision(reqId, "APPROVED");
            return;
        }

        const rejectBtn = event.target.closest("button[data-req-reject]");
        if (rejectBtn) {
            const reqId = rejectBtn.getAttribute("data-req-reject");
            await handleDecision(reqId, "REJECTED");
            return;
        }

        const deleteReqBtn = event.target.closest("button[data-req-delete]");
        if (deleteReqBtn) {
            const reqId = deleteReqBtn.getAttribute("data-req-delete");
            const studentName = deleteReqBtn.getAttribute("data-req-student");
            if (!confirm(`Delete participation request from ${studentName}?`)) return;
            const res = await fetch(`/api/organizer/${currentUser.id}/requests/${reqId}`, {
                method: "DELETE"
            });
            const data = await res.json().catch(() => ({}));
            showBanner(data.message || "Deleted request.", res.ok ? "success" : "error");
            await loadDashboard();
            return;
        }

        const togglePerfBtn = event.target.closest("button[data-perf-toggle]");
        if (togglePerfBtn) {
            const perfId = togglePerfBtn.getAttribute("data-perf-toggle");
            const nextStatus = togglePerfBtn.getAttribute("data-next-status");
            const res = await fetch(`/api/organizer/${currentUser.id}/performances/${perfId}/status`, {
                method: "PATCH",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({ status: nextStatus })
            });
            const data = await res.json().catch(() => ({}));
            showBanner(data.message || "Updated performance.", res.ok ? "success" : "error");
            await loadDashboard();
            return;
        }

        const deletePerfBtn = event.target.closest("button[data-perf-delete]");
        if (deletePerfBtn) {
            const perfId = deletePerfBtn.getAttribute("data-perf-delete");
            const perfName = deletePerfBtn.getAttribute("data-perf-name");
            if (!confirm(`Delete performance "${perfName}"?`)) return;
            const res = await fetch(`/api/organizer/${currentUser.id}/performances/${perfId}`, {
                method: "DELETE"
            });
            const data = await res.json().catch(() => ({}));
            showBanner(data.message || "Deleted performance.", res.ok ? "success" : "error");
            await loadDashboard();
            return;
        }

        const editEventBtn = event.target.closest("button[data-edit-event]");
        if (editEventBtn) {
            const eventId = Number(editEventBtn.getAttribute("data-edit-event"));
            openEditModal(eventId);
            return;
        }

        const deleteEvRegBtn = event.target.closest("button[data-evreg-delete]");
        if (deleteEvRegBtn) {
            const regId = deleteEvRegBtn.getAttribute("data-evreg-delete");
            const studentName = deleteEvRegBtn.getAttribute("data-evreg-student");
            if (!confirm(`Delete event registration for ${studentName}?`)) return;
            const res = await fetch(`/api/organizer/${currentUser.id}/event-registrations/${regId}`, {
                method: "DELETE"
            });
            const data = await res.json().catch(() => ({}));
            showBanner(data.message || "Removed registration.", res.ok ? "success" : "error");
            await loadDashboard();
        }
    });

    async function handleDecision(requestId, decision) {
        const res = await fetch(`/api/organizer/${currentUser.id}/requests/${requestId}`, {
            method: "PATCH",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ decision })
        });
        const data = await res.json().catch(() => ({}));
        showBanner(data.message || "Request updated.", res.ok ? "success" : "error");
        await loadDashboard();
    }

    function openEditModal(eventId) {
        const ev = (dashboardData.assignedEvents || []).find((e) => Number(e.id) === eventId);
        if (!ev) return;
        document.getElementById("editEventId").value = String(ev.id);
        document.getElementById("editEventName").value = ev.eventName || "";
        document.getElementById("editEventVenue").value = ev.venue || "";
        document.getElementById("editEventCapacity").value = String(ev.maxCapacity || 100);
        document.getElementById("editEventStart").value = toInputDateTime(ev.startDateTime);
        document.getElementById("editEventEnd").value = toInputDateTime(ev.endDateTime);
        document.getElementById("editEventDesc").value = ev.description || "";
        editEventModal.hidden = false;
    }

    function closeEditModal() {
        editEventModal.hidden = true;
    }

    closeEditModalBtn.addEventListener("click", closeEditModal);
    cancelEditModalBtn.addEventListener("click", closeEditModal);
    editEventModal.addEventListener("click", (event) => {
        if (event.target === editEventModal) closeEditModal();
    });

    editEventForm.addEventListener("submit", async (event) => {
        event.preventDefault();
        const eventId = document.getElementById("editEventId").value;
        const ev = (dashboardData.assignedEvents || []).find((e) => Number(e.id) === Number(eventId));
        if (!ev) return;

        try {
            const res = await fetch(`/api/events/${eventId}`, {
                method: "PUT",
                headers: {
                    "Content-Type": "application/json",
                    "X-Actor-Id": String(currentUser.id),
                    "X-Actor-Name": currentUser.fullName || "Organizer",
                    "X-Actor-Email": currentUser.email || "",
                    "X-Actor-Role": "ORGANIZER"
                },
                body: JSON.stringify({
                    eventName: document.getElementById("editEventName").value.trim(),
                    category: ev.category,
                    categoryId: ev.categoryId,
                    imageUrl: ev.imageUrl,
                    venue: document.getElementById("editEventVenue").value.trim(),
                    maxCapacity: Number(document.getElementById("editEventCapacity").value || 100),
                    startDateTime: document.getElementById("editEventStart").value,
                    endDateTime: document.getElementById("editEventEnd").value,
                    description: document.getElementById("editEventDesc").value.trim(),
                    organizerName: ev.organizerName || currentUser.fullName
                })
            });

            if (!res.ok) {
                showBanner("Unable to update event.", "error");
                return;
            }
            closeEditModal();
            showBanner("Event updated (logged for Admin review)!", "success");
            await loadDashboard();
        } catch {
            showBanner("Server error updating event.", "error");
        }
    });

    window.addEventListener("eventhive:auth-changed", () => {
        const user = getLoggedInUser();
        if (!user || (user.role || "").toUpperCase() !== "ORGANIZER") {
            window.location.href = "/login.html";
        }
    });

    loadDashboard();
})();
