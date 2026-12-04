// EventHive Student Dashboard Logic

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

    if ((currentUser.role || "").toUpperCase() !== "STUDENT") {
        window.location.href = "/events.html";
        return;
    }

    // DOM Elements
    const studentWelcomeName = document.getElementById("studentWelcomeName");
    const studentSubtitle = document.getElementById("studentSubtitle");
    const statOpenEvents = document.getElementById("statOpenEvents");
    const statMyRegistrations = document.getElementById("statMyRegistrations");
    const statParticipantCount = document.getElementById("statParticipantCount");
    const statAudienceCount = document.getElementById("statAudienceCount");
    const registrationsBadge = document.getElementById("registrationsBadge");
    const dashboardBanner = document.getElementById("dashboardBanner");

    const dashTabs = document.querySelectorAll(".dash-tab");
    const dashPanels = document.querySelectorAll(".dash-panel");

    const searchInput = document.getElementById("searchInput");
    const categoryFilter = document.getElementById("categoryFilter");
    const statusFilter = document.getElementById("statusFilter");
    const datePreset = document.getElementById("datePreset");
    const dateFromInput = document.getElementById("dateFrom");
    const dateToInput = document.getElementById("dateTo");
    const sortBySelect = document.getElementById("sortBy");
    const resetFiltersBtn = document.getElementById("resetFiltersBtn");
    const categoryChips = document.getElementById("categoryChips");
    const resultsSummary = document.getElementById("resultsSummary");
    const dashboardEventGrid = document.getElementById("dashboardEventGrid");

    const regFilterPills = document.querySelectorAll(".reg-pill");
    const registrationsList = document.getElementById("registrationsList");
    const performanceRequestsList = document.getElementById("performanceRequestsList");
    const performancesModal = document.getElementById("performancesModal");
    const perfModalCategory = document.getElementById("perfModalCategory");
    const perfModalTitle = document.getElementById("perfModalTitle");
    const perfModalBody = document.getElementById("perfModalBody");
    const closePerfModalBtn = document.getElementById("closePerfModalBtn");

    const profileForm = document.getElementById("profileForm");
    const profileFullName = document.getElementById("profileFullName");
    const profileEmail = document.getElementById("profileEmail");
    const profileRollNumber = document.getElementById("profileRollNumber");
    const profileDepartment = document.getElementById("profileDepartment");
    const profileYearSemester = document.getElementById("profileYearSemester");
    const profileContactNumber = document.getElementById("profileContactNumber");
    const saveProfileBtn = document.getElementById("saveProfileBtn");

    let allEvents = [];
    let myRegistrations = [];
    let myPerformanceRequests = [];
    let currentRegFilter = "ALL";
    let activePerfModalEventId = null;
    let bannerTimer = null;

    function escapeHtml(text) {
        const div = document.createElement("div");
        div.textContent = text == null ? "" : String(text);
        return div.innerHTML;
    }

    function showBanner(message, type = "success") {
        dashboardBanner.textContent = message;
        dashboardBanner.className = `dashboard-banner ${type}`;
        dashboardBanner.hidden = false;

        if (bannerTimer) clearTimeout(bannerTimer);
        bannerTimer = setTimeout(() => {
            dashboardBanner.hidden = true;
        }, 5000);
    }

    function formatDisplayDate(isoDateTime) {
        if (!isoDateTime) return "TBA";
        const d = new Date(isoDateTime);
        if (Number.isNaN(d.getTime())) return "TBA";
        return d.toLocaleDateString("en-IN", {
            day: "numeric",
            month: "short",
            year: "numeric"
        });
    }

    function formatDisplayTimeRange(startIso, endIso) {
        if (!startIso || !endIso) return "TBA";
        const start = new Date(startIso);
        const end = new Date(endIso);
        if (Number.isNaN(start.getTime()) || Number.isNaN(end.getTime())) return "TBA";
        const fmt = (d) =>
            d.toLocaleTimeString("en-IN", {
                hour: "2-digit",
                minute: "2-digit"
            });
        return `${fmt(start)} – ${fmt(end)}`;
    }

    function toIsoDateString(date) {
        const y = date.getFullYear();
        const m = String(date.getMonth() + 1).padStart(2, "0");
        const d = String(date.getDate()).padStart(2, "0");
        return `${y}-${m}-${d}`;
    }

    function extractEventDateKey(event) {
        if (event.eventDate) return String(event.eventDate).slice(0, 10);
        if (event.startDateTime) return String(event.startDateTime).slice(0, 10);
        return "";
    }

    function getFallbackImage(category) {
        const c = (category || "").toLowerCase();
        if (c.includes("tech")) return "/assets/images/events/hackathon-banner.svg";
        if (c.includes("festival")) return "/assets/images/events/christmas-banner.svg";
        if (c.includes("cultural")) return "/assets/images/events/deepotsav-banner.svg";
        return "/assets/images/events/farewell-banner.svg";
    }

    function updateWelcomeHeader(profile) {
        const displayName = profile.fullName || currentUser.fullName || "Student";
        studentWelcomeName.textContent = displayName.split(" ")[0];

        const extraParts = [];
        if (profile.rollNumber) extraParts.push(`Roll No: ${profile.rollNumber}`);
        if (profile.department) extraParts.push(profile.department);
        if (profile.yearSemester) extraParts.push(profile.yearSemester);

        if (extraParts.length > 0) {
            studentSubtitle.textContent = `${extraParts.join(" • ")} — Browse campus events and manage your registrations.`;
        }
    }

    function updateStats() {
        const openEventsCount = allEvents.filter((e) => e.registrationOpen).length;
        const confirmed = myRegistrations.filter((r) => r.status === "CONFIRMED");
        const participants = confirmed.filter((r) => r.registrationType === "PARTICIPANT");
        const audience = confirmed.filter((r) => r.registrationType === "AUDIENCE");

        statOpenEvents.textContent = String(openEventsCount);
        statMyRegistrations.textContent = String(confirmed.length);
        statParticipantCount.textContent = String(participants.length);
        statAudienceCount.textContent = String(audience.length);
        registrationsBadge.textContent = String(confirmed.length);
    }

    function populateCategoryControls() {
        const categories = Array.from(
            new Set(
                allEvents
                    .map((e) => (e.category || "").trim())
                    .filter(Boolean)
            )
        ).sort();

        const currentSelection = categoryFilter.value || "ALL";
        categoryFilter.innerHTML = `<option value="ALL">All Categories</option>`;
        categories.forEach((cat) => {
            const opt = document.createElement("option");
            opt.value = cat;
            opt.textContent = cat;
            categoryFilter.appendChild(opt);
        });
        if (categories.includes(currentSelection)) {
            categoryFilter.value = currentSelection;
        }

        categoryChips.innerHTML = "";
        ["ALL", ...categories].forEach((cat) => {
            const btn = document.createElement("button");
            btn.type = "button";
            btn.className = `category-chip ${categoryFilter.value === cat ? "active" : ""}`;
            btn.textContent = cat === "ALL" ? "All Categories" : cat;
            btn.addEventListener("click", () => {
                categoryFilter.value = cat;
                syncCategoryChips();
                renderBrowseEvents();
            });
            categoryChips.appendChild(btn);
        });
    }

    function syncCategoryChips() {
        const selected = categoryFilter.value;
        categoryChips.querySelectorAll(".category-chip").forEach((chip) => {
            const isAll = chip.textContent === "All Categories" && selected === "ALL";
            const isMatch = chip.textContent === selected;
            chip.classList.toggle("active", isAll || isMatch);
        });
    }

    function applyDatePreset(preset) {
        const today = new Date();
        if (preset === "ALL") {
            dateFromInput.value = "";
            dateToInput.value = "";
        } else if (preset === "TODAY") {
            const iso = toIsoDateString(today);
            dateFromInput.value = iso;
            dateToInput.value = iso;
        } else if (preset === "WEEK") {
            const end = new Date(today);
            end.setDate(today.getDate() + 7);
            dateFromInput.value = toIsoDateString(today);
            dateToInput.value = toIsoDateString(end);
        } else if (preset === "MONTH") {
            const start = new Date(today.getFullYear(), today.getMonth(), 1);
            const end = new Date(today.getFullYear(), today.getMonth() + 1, 0);
            dateFromInput.value = toIsoDateString(start);
            dateToInput.value = toIsoDateString(end);
        }
    }

    function getFilteredEvents() {
        const q = searchInput.value.trim().toLowerCase();
        const cat = categoryFilter.value;
        const status = statusFilter.value;
        const fromDate = dateFromInput.value;
        const toDate = dateToInput.value;
        const sortBy = sortBySelect.value;

        const filtered = allEvents.filter((event) => {
            if (q) {
                const haystack = [
                    event.eventName,
                    event.description,
                    event.category,
                    event.venue,
                    event.organizerName
                ]
                    .filter(Boolean)
                    .join(" ")
                    .toLowerCase();
                if (!haystack.includes(q)) return false;
            }

            if (cat !== "ALL" && (event.category || "").toUpperCase() !== cat.toUpperCase()) {
                return false;
            }

            if (status !== "ALL" && (event.status || "").toLowerCase() !== status.toLowerCase()) {
                return false;
            }

            const dateKey = extractEventDateKey(event);
            if (fromDate && (!dateKey || dateKey < fromDate)) {
                return false;
            }
            if (toDate && (!dateKey || dateKey > toDate)) {
                return false;
            }

            return true;
        });

        filtered.sort((a, b) => {
            if (sortBy === "NAME_ASC") {
                return (a.eventName || "").localeCompare(b.eventName || "");
            }
            if (sortBy === "POPULAR") {
                return (b.confirmedCount || 0) - (a.confirmedCount || 0);
            }
            const timeA = new Date(a.startDateTime || 0).getTime();
            const timeB = new Date(b.startDateTime || 0).getTime();
            return sortBy === "DATE_DESC" ? timeB - timeA : timeA - timeB;
        });

        return filtered;
    }

    function getRegistrationForEvent(eventId) {
        return myRegistrations.find((r) => Number(r.eventId) === Number(eventId)) || null;
    }

    function renderBrowseEvents() {
        const filtered = getFilteredEvents();
        resultsSummary.textContent = `Showing ${filtered.length} of ${allEvents.length} events`;

        if (filtered.length === 0) {
            dashboardEventGrid.innerHTML = `
                <div class="empty-state">
                    No events match your current search or filters. Try adjusting the category or date range.
                </div>
            `;
            return;
        }

        dashboardEventGrid.innerHTML = filtered
            .map((event) => {
                const existingReg = getRegistrationForEvent(event.id);
                const isConfirmed = existingReg && existingReg.status === "CONFIRMED";
                const maxCap = event.maxCapacity || 100;
                const confirmedCount = event.confirmedCount || 0;
                const pct = Math.min(100, Math.round((confirmedCount / maxCap) * 100));
                const statusClass = (event.status || "upcoming").toLowerCase();
                const bannerUrl = event.imageUrl || getFallbackImage(event.category);

                let regControlsHtml = "";
                if (isConfirmed) {
                    const currentType = existingReg.registrationType;
                    const altType = currentType === "PARTICIPANT" ? "AUDIENCE" : "PARTICIPANT";
                    const altLabel = altType === "PARTICIPANT" ? "Participant" : "Audience";
                    regControlsHtml = `
                        <div class="registered-badge-row">
                            <span>✓ Registered as ${escapeHtml(currentType)}</span>
                        </div>
                        ${
                            event.registrationOpen
                                ? `
                            <div class="registered-actions-row">
                                <button
                                    type="button"
                                    class="switch-type-btn"
                                    data-action="switch"
                                    data-reg-id="${existingReg.id}"
                                    data-target-type="${altType}"
                                >
                                    Switch to ${altLabel}
                                </button>
                                <button
                                    type="button"
                                    class="cancel-reg-btn"
                                    data-action="cancel"
                                    data-reg-id="${existingReg.id}"
                                >
                                    Cancel
                                </button>
                            </div>
                        `
                                : ""
                        }
                    `;
                } else if (!event.registrationOpen) {
                    regControlsHtml = `<div class="closed-badge">Registration Closed</div>`;
                } else if (confirmedCount >= maxCap) {
                    regControlsHtml = `<div class="closed-badge">Event Full</div>`;
                } else {
                    regControlsHtml = `
                        <div class="dash-reg-buttons">
                            <button
                                type="button"
                                class="reg-action-btn participant"
                                data-action="register"
                                data-event-id="${event.id}"
                                data-reg-type="PARTICIPANT"
                            >
                                Register as Participant
                            </button>
                            <button
                                type="button"
                                class="reg-action-btn audience"
                                data-action="register"
                                data-event-id="${event.id}"
                                data-reg-type="AUDIENCE"
                            >
                                Register as Audience
                            </button>
                        </div>
                    `;
                }

                return `
                    <article class="dash-event-card">
                        <div class="dash-card-media">
                            <img src="${escapeHtml(bannerUrl)}" alt="${escapeHtml(event.eventName)}">
                            <span class="dash-status-pill ${escapeHtml(statusClass)}">${escapeHtml(event.status)}</span>
                        </div>

                        <div class="dash-card-body">
                            <span class="dash-card-category">${escapeHtml(event.category || "EVENT")}</span>
                            <h3>${escapeHtml(event.eventName)}</h3>
                            <p class="dash-card-desc">${escapeHtml(event.description || "")}</p>

                            <div class="dash-card-meta">
                                <span><strong>Date:</strong> ${escapeHtml(formatDisplayDate(event.startDateTime))}</span>
                                <span><strong>Time:</strong> ${escapeHtml(formatDisplayTimeRange(event.startDateTime, event.endDateTime))}</span>
                                <span><strong>Venue:</strong> ${escapeHtml(event.venue || "Campus Venue")}</span>
                                <span><strong>Organizer:</strong> ${escapeHtml(event.organizerName || "EventHive")}</span>
                            </div>

                            <div class="capacity-wrap">
                                <div class="capacity-label">
                                    <span>${confirmedCount} / ${maxCap} registered</span>
                                    <span>${event.participantCount || 0} Participant • ${event.audienceCount || 0} Audience</span>
                                </div>
                                <div class="capacity-bar">
                                    <div class="capacity-fill" style="width: ${pct}%"></div>
                                </div>
                            </div>

                            <div class="dash-reg-box">
                                ${regControlsHtml}
                                <div class="dash-card-footer-row">
                                    <a href="/event-details.html?id=${event.id}" class="dash-card-footer-link">
                                        View Details →
                                    </a>
                                    <button
                                        type="button"
                                        class="perf-modal-trigger"
                                        data-action="open-performances"
                                        data-event-id="${event.id}"
                                    >
                                        Performances &amp; Acts →
                                    </button>
                                </div>
                            </div>
                        </div>
                    </article>
                `;
            })
            .join("");
    }

    function renderRegistrations() {
        const filtered = myRegistrations.filter((reg) => {
            if (currentRegFilter === "ALL") return true;
            if (currentRegFilter === "CONFIRMED" || currentRegFilter === "CANCELLED") {
                return reg.status === currentRegFilter;
            }
            return reg.status === "CONFIRMED" && reg.registrationType === currentRegFilter;
        });

        if (filtered.length === 0) {
            registrationsList.innerHTML = `
                <div class="empty-state">
                    No registrations found for this filter. Browse events to register as an Audience member or Participant!
                </div>
            `;
            return;
        }

        registrationsList.innerHTML = filtered
            .map((reg) => {
                const isConfirmed = reg.status === "CONFIRMED";
                const typeClass = reg.registrationType === "PARTICIPANT" ? "type-participant" : "type-audience";
                const statusClass = isConfirmed ? "status-confirmed" : "status-cancelled";
                const altType = reg.registrationType === "PARTICIPANT" ? "AUDIENCE" : "PARTICIPANT";
                const altLabel = altType === "PARTICIPANT" ? "Participant" : "Audience";

                return `
                    <article class="reg-item-card">
                        <div class="reg-item-top">
                            <div>
                                <span class="dash-card-category">${escapeHtml(reg.category || "EVENT")}</span>
                                <h3>${escapeHtml(reg.eventName)}</h3>
                            </div>
                            <div class="reg-status-tags">
                                <span class="tag-pill ${typeClass}">${escapeHtml(reg.registrationType)}</span>
                                <span class="tag-pill ${statusClass}">${escapeHtml(reg.status)}</span>
                            </div>
                        </div>

                        <div class="reg-item-meta">
                            <span><strong>Date:</strong> ${escapeHtml(formatDisplayDate(reg.startDateTime))}</span>
                            <span><strong>Venue:</strong> ${escapeHtml(reg.venue || "Campus Venue")}</span>
                            <span><strong>Event Status:</strong> ${escapeHtml(reg.eventStatus || "Upcoming")}</span>
                            <span><strong>Registered:</strong> ${escapeHtml(formatDisplayDate(reg.registeredAt))}</span>
                        </div>

                        <div class="reg-item-actions">
                            <a href="/event-details.html?id=${reg.eventId}" class="dash-card-footer-link">
                                View Event Details →
                            </a>

                            <div class="registered-actions-row">
                                ${
                                    isConfirmed && reg.registrationOpen
                                        ? `
                                    <button
                                        type="button"
                                        class="switch-type-btn"
                                        data-action="switch"
                                        data-reg-id="${reg.id}"
                                        data-target-type="${altType}"
                                    >
                                        Switch to ${altLabel}
                                    </button>
                                    <button
                                        type="button"
                                        class="cancel-reg-btn"
                                        data-action="cancel"
                                        data-reg-id="${reg.id}"
                                    >
                                        Cancel
                                    </button>
                                `
                                        : !isConfirmed && reg.registrationOpen
                                        ? `
                                    <button
                                        type="button"
                                        class="reg-action-btn participant"
                                        data-action="register"
                                        data-event-id="${reg.eventId}"
                                        data-reg-type="PARTICIPANT"
                                    >
                                        Re-register Participant
                                    </button>
                                    <button
                                        type="button"
                                        class="reg-action-btn audience"
                                        data-action="register"
                                        data-event-id="${reg.eventId}"
                                        data-reg-type="AUDIENCE"
                                    >
                                        Re-register Audience
                                    </button>
                                `
                                        : ""
                                }
                            </div>
                        </div>
                    </article>
                `;
            })
            .join("");
    }

    function renderPerformanceRequests() {
        if (!performanceRequestsList) return;
        if (myPerformanceRequests.length === 0) {
            performanceRequestsList.innerHTML = `
                <div class="empty-state">
                    You haven't sent any performance participation requests yet. Open "Performances &amp; Acts" on an event card to request a slot!
                </div>
            `;
            return;
        }

        performanceRequestsList.innerHTML = myPerformanceRequests
            .map((req) => {
                const statusLower = (req.status || "PENDING").toLowerCase();
                const statusLabel = req.status === "APPROVED" ? "ALLOWED" : req.status;
                const modeClass = req.participationMode === "GROUP" ? "type-audience" : "type-participant";
                return `
                    <article class="reg-item-card">
                        <div class="reg-item-top">
                            <div>
                                <span class="dash-card-category">${escapeHtml(req.eventName)}</span>
                                <h3>${escapeHtml(req.activityName)}</h3>
                            </div>
                            <div class="reg-status-tags">
                                <span class="tag-pill ${modeClass}">${escapeHtml(req.participationMode)}</span>
                                <span class="tag-pill status-${escapeHtml(statusLower)}">${escapeHtml(statusLabel)}</span>
                            </div>
                        </div>

                        <div class="reg-item-meta">
                            <span><strong>Requested:</strong> ${escapeHtml(formatDisplayDate(req.registeredAt))}</span>
                            <span><strong>Notes:</strong> ${escapeHtml(req.notes || "—")}</span>
                        </div>

                        <div class="reg-item-actions">
                            <a href="/event-details.html?id=${req.eventId}" class="dash-card-footer-link">
                                View Event Details →
                            </a>
                            ${
                                req.status === "PENDING"
                                    ? `<button
                                        type="button"
                                        class="cancel-reg-btn"
                                        data-perf-cancel="${req.id}"
                                    >
                                        Cancel Request
                                    </button>`
                                    : ""
                            }
                        </div>
                    </article>
                `;
            })
            .join("");
    }

    async function openPerformancesModal(eventId) {
        activePerfModalEventId = eventId;
        const ev = allEvents.find((e) => Number(e.id) === Number(eventId));
        perfModalCategory.textContent = ev ? `${ev.category || "EVENT"} • PERFORMANCES` : "EVENT PERFORMANCES";
        perfModalTitle.textContent = ev ? ev.eventName : "Performances";
        perfModalBody.innerHTML = `<p class="loading-state">Loading performances...</p>`;
        performancesModal.hidden = false;

        try {
            const res = await fetch(`/api/performances/event/${eventId}`);
            const performances = res.ok ? await res.json() : [];

            if (performances.length === 0) {
                perfModalBody.innerHTML = `
                    <div class="empty-state">
                        No performances have been added for this event yet by the organizer.
                    </div>
                `;
                return;
            }

            perfModalBody.innerHTML = performances
                .map((perf) => {
                    const existing = myPerformanceRequests.find(
                        (r) => Number(r.activityId) === Number(perf.id) && r.status !== "CANCELLED"
                    );
                    const isOpen = (perf.status || "OPEN").toUpperCase() === "OPEN";

                    let actionArea = "";
                    if (existing && (existing.status === "PENDING" || existing.status === "APPROVED")) {
                        const statusLower = existing.status.toLowerCase();
                        const label = existing.status === "APPROVED" ? "Allowed by Organizer" : "Pending Organizer Approval";
                        actionArea = `
                            <div class="reg-status-tags">
                                <span class="tag-pill status-${escapeHtml(statusLower)}">${escapeHtml(label)}</span>
                                <span class="tag-pill type-participant">${escapeHtml(existing.participationMode)}</span>
                            </div>
                        `;
                    } else if (!isOpen) {
                        actionArea = `<div class="closed-badge">Entries Closed by Organizer</div>`;
                    } else {
                        const modeOptions =
                            perf.participationType === "BOTH"
                                ? `<option value="SOLO">SOLO</option><option value="GROUP">GROUP</option>`
                                : `<option value="${escapeHtml(perf.participationType)}">${escapeHtml(perf.participationType)}</option>`;

                        actionArea = `
                            <form class="perf-request-form" data-perf-form="${perf.id}">
                                <select name="participationMode" aria-label="Participation mode">
                                    ${modeOptions}
                                </select>
                                <input type="text" name="notes" placeholder="Act / song / team note (optional)">
                                <button type="submit" class="perf-submit-btn">Send Request →</button>
                            </form>
                        `;
                    }

                    return `
                        <article class="perf-request-card">
                            <div class="perf-request-top">
                                <div>
                                    <span class="dash-card-category">${escapeHtml(perf.participationType)} • ${perf.approvedCount || 0}/${perf.maxCapacity} slots</span>
                                    <h3>${escapeHtml(perf.name)}</h3>
                                </div>
                                <span class="tag-pill ${isOpen ? "status-confirmed" : "status-cancelled"}">${escapeHtml(perf.status)}</span>
                            </div>
                            <p class="dash-card-desc">${escapeHtml(perf.description)}</p>
                            ${perf.eligibilityCriteria ? `<p class="dash-card-desc"><strong>Rule:</strong> ${escapeHtml(perf.eligibilityCriteria)}</p>` : ""}
                            ${actionArea}
                        </article>
                    `;
                })
                .join("");
        } catch (error) {
            console.error("Load performances error:", error);
            perfModalBody.innerHTML = `<div class="empty-state">Unable to load performances.</div>`;
        }
    }

    async function fetchDashboardData() {
        try {
            const [eventsRes, regsRes, perfReqsRes, profileRes] = await Promise.all([
                fetch("/api/events"),
                fetch(`/api/registrations/student/${currentUser.id}`),
                fetch(`/api/performances/student/${currentUser.id}`),
                fetch(`/api/users/${currentUser.id}`)
            ]);

            if (!eventsRes.ok) throw new Error("Unable to fetch events");

            allEvents = await eventsRes.json();
            myRegistrations = regsRes.ok ? await regsRes.json() : [];
            myPerformanceRequests = perfReqsRes.ok ? await perfReqsRes.json() : [];

            if (profileRes.ok) {
                const profile = await profileRes.json();
                populateProfileForm(profile);
                updateWelcomeHeader(profile);
            } else {
                updateWelcomeHeader(currentUser);
            }

            populateCategoryControls();
            updateStats();
            renderBrowseEvents();
            renderRegistrations();
            renderPerformanceRequests();
        } catch (error) {
            console.error("Dashboard load error:", error);
            dashboardEventGrid.innerHTML = `
                <div class="empty-state">Unable to load dashboard data. Please refresh and try again.</div>
            `;
        }
    }

    function populateProfileForm(profile) {
        profileFullName.value = profile.fullName || "";
        profileEmail.value = profile.email || "";
        profileRollNumber.value = profile.rollNumber || "";
        profileDepartment.value = profile.department || "";
        profileYearSemester.value = profile.yearSemester || "";
        profileContactNumber.value = profile.contactNumber || "";
    }

    async function handleRegistrationAction(button) {
        const action = button.getAttribute("data-action");
        if (!action) return;

        button.disabled = true;

        try {
            let response;
            if (action === "register") {
                const eventId = Number(button.getAttribute("data-event-id"));
                const registrationType = button.getAttribute("data-reg-type");
                response = await fetch("/api/registrations", {
                    method: "POST",
                    headers: { "Content-Type": "application/json" },
                    body: JSON.stringify({
                        eventId,
                        studentId: currentUser.id,
                        registrationType
                    })
                });
            } else if (action === "switch") {
                const regId = Number(button.getAttribute("data-reg-id"));
                const registrationType = button.getAttribute("data-target-type");
                response = await fetch(`/api/registrations/${regId}/type`, {
                    method: "PATCH",
                    headers: { "Content-Type": "application/json" },
                    body: JSON.stringify({
                        studentId: currentUser.id,
                        registrationType
                    })
                });
            } else if (action === "cancel") {
                const regId = Number(button.getAttribute("data-reg-id"));
                response = await fetch(`/api/registrations/${regId}?studentId=${currentUser.id}`, {
                    method: "DELETE"
                });
            }

            const data = await response.json().catch(() => ({}));
            if (!response.ok) {
                showBanner(data.message || "Action failed. Please try again.", "error");
                button.disabled = false;
                return;
            }

            showBanner(data.message || "Registration updated!", "success");
            await fetchDashboardData();
        } catch (error) {
            console.error("Registration error:", error);
            showBanner("Unable to reach server. Please try again.", "error");
            button.disabled = false;
        }
    }

    // Event Listeners
    dashTabs.forEach((tab) => {
        tab.addEventListener("click", () => {
            const target = tab.getAttribute("data-tab");
            dashTabs.forEach((t) => {
                const isSelected = t === tab;
                t.classList.toggle("active", isSelected);
                t.setAttribute("aria-selected", isSelected ? "true" : "false");
            });
            dashPanels.forEach((panel) => {
                const match = panel.id === `tab-${target}`;
                panel.classList.toggle("active", match);
                panel.hidden = !match;
            });
        });
    });

    regFilterPills.forEach((pill) => {
        pill.addEventListener("click", () => {
            currentRegFilter = pill.getAttribute("data-reg-filter") || "ALL";
            regFilterPills.forEach((p) => p.classList.toggle("active", p === pill));
            renderRegistrations();
        });
    });

    searchInput.addEventListener("input", renderBrowseEvents);
    categoryFilter.addEventListener("change", () => {
        syncCategoryChips();
        renderBrowseEvents();
    });
    statusFilter.addEventListener("change", renderBrowseEvents);
    sortBySelect.addEventListener("change", renderBrowseEvents);

    datePreset.addEventListener("change", () => {
        applyDatePreset(datePreset.value);
        renderBrowseEvents();
    });

    [dateFromInput, dateToInput].forEach((input) => {
        input.addEventListener("change", () => {
            datePreset.value = dateFromInput.value || dateToInput.value ? "CUSTOM" : "ALL";
            renderBrowseEvents();
        });
    });

    resetFiltersBtn.addEventListener("click", () => {
        searchInput.value = "";
        categoryFilter.value = "ALL";
        statusFilter.value = "ALL";
        datePreset.value = "ALL";
        dateFromInput.value = "";
        dateToInput.value = "";
        sortBySelect.value = "DATE_ASC";
        syncCategoryChips();
        renderBrowseEvents();
    });

    dashboardEventGrid.addEventListener("click", (event) => {
        const btn = event.target.closest("button[data-action]");
        if (!btn) return;
        if (btn.getAttribute("data-action") === "open-performances") {
            openPerformancesModal(Number(btn.getAttribute("data-event-id")));
            return;
        }
        handleRegistrationAction(btn);
    });

    registrationsList.addEventListener("click", (event) => {
        const btn = event.target.closest("button[data-action]");
        if (btn) handleRegistrationAction(btn);
    });

    if (performanceRequestsList) {
        performanceRequestsList.addEventListener("click", async (event) => {
            const btn = event.target.closest("button[data-perf-cancel]");
            if (!btn) return;
            const reqId = btn.getAttribute("data-perf-cancel");
            btn.disabled = true;
            const res = await fetch(`/api/performances/request/${reqId}?studentId=${currentUser.id}`, {
                method: "DELETE"
            });
            const data = await res.json().catch(() => ({}));
            showBanner(data.message || "Request cancelled.", res.ok ? "success" : "error");
            await fetchDashboardData();
        });
    }

    if (closePerfModalBtn) {
        closePerfModalBtn.addEventListener("click", () => {
            performancesModal.hidden = true;
        });
    }

    if (performancesModal) {
        performancesModal.addEventListener("click", (event) => {
            if (event.target === performancesModal) performancesModal.hidden = true;
        });
    }

    if (perfModalBody) {
        perfModalBody.addEventListener("submit", async (event) => {
            const form = event.target.closest("form[data-perf-form]");
            if (!form) return;
            event.preventDefault();
            const activityId = Number(form.getAttribute("data-perf-form"));
            const participationMode = form.querySelector('select[name="participationMode"]').value;
            const notes = form.querySelector('input[name="notes"]').value.trim();

            try {
                const res = await fetch("/api/performances/request", {
                    method: "POST",
                    headers: { "Content-Type": "application/json" },
                    body: JSON.stringify({
                        activityId,
                        studentId: currentUser.id,
                        participationMode,
                        notes
                    })
                });
                const data = await res.json().catch(() => ({}));
                if (!res.ok) {
                    showBanner(data.message || "Could not send request.", "error");
                    return;
                }
                showBanner(data.message || "Participation request sent!", "success");
                await fetchDashboardData();
                if (activePerfModalEventId) {
                    await openPerformancesModal(activePerfModalEventId);
                }
            } catch {
                showBanner("Unable to send performance request.", "error");
            }
        });
    }

    profileForm.addEventListener("submit", async (event) => {
        event.preventDefault();
        saveProfileBtn.disabled = true;
        saveProfileBtn.textContent = "Saving...";

        try {
            const response = await fetch(`/api/users/${currentUser.id}/profile`, {
                method: "PUT",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({
                    fullName: profileFullName.value.trim(),
                    rollNumber: profileRollNumber.value.trim(),
                    department: profileDepartment.value.trim(),
                    yearSemester: profileYearSemester.value.trim(),
                    contactNumber: profileContactNumber.value.trim()
                })
            });

            const data = await response.json().catch(() => ({}));
            if (!response.ok) {
                showBanner(data.message || "Unable to update profile.", "error");
            } else {
                const updatedSession = {
                    ...currentUser,
                    fullName: data.fullName || currentUser.fullName
                };
                localStorage.setItem(USER_STORAGE_KEY, JSON.stringify(updatedSession));
                window.dispatchEvent(new CustomEvent("eventhive:auth-changed"));
                updateWelcomeHeader(data);
                showBanner(data.message || "Profile updated successfully!", "success");
            }
        } catch (error) {
            console.error("Profile save error:", error);
            showBanner("Unable to connect to the server.", "error");
        } finally {
            saveProfileBtn.disabled = false;
            saveProfileBtn.innerHTML = "Save Profile <span>→</span>";
        }
    });

    window.addEventListener("eventhive:auth-changed", () => {
        if (!getLoggedInUser()) {
            window.location.href = "/login.html";
        }
    });

    fetchDashboardData();
})();
