
// // ==============================
// // EVENT CATEGORY FILTER
// // ==============================

// const eventTabs = document.querySelectorAll(".event-tab");
// const eventCards = document.querySelectorAll(".event-card");

// eventTabs.forEach(tab => {

//     tab.addEventListener("click", () => {

//         // Remove active class from all tabs
//         eventTabs.forEach(item => {
//             item.classList.remove("active");
//         });

//         // Activate selected tab
//         tab.classList.add("active");

//         const selectedCategory = tab.textContent.trim().toLowerCase();

//         // Filter event cards
//         eventCards.forEach(card => {

//             const eventStatus = card.dataset.status;

//             if (
//                 selectedCategory === "all events" ||
//                 selectedCategory === eventStatus
//             ) {
//                 card.style.display = "block";
//             } else {
//                 card.style.display = "none";
//             }

//         });

//     });

// });


const eventTabs = document.querySelectorAll(".event-tab");
const eventGrid = document.querySelector(".event-grid");

// Fetch events from the Java backend
async function loadEvents() {
    try {
        const response = await fetch("/api/events");

        if (!response.ok) {
            throw new Error("Unable to fetch events");
        }

        const events = await response.json();

        if (!Array.isArray(events) || events.length === 0) {
            filterEvents("all events");
            return;
        }

        displayEvents(events);

    } catch (error) {
        console.error("Error:", error);
        if (document.querySelectorAll(".event-card").length === 0) {
            eventGrid.innerHTML =
                "<p>Unable to load events. Please try again.</p>";
        } else {
            filterEvents("all events");
        }
    }
}

function resolveEventCardImage(event) {
    const name = (event.eventName || "").toLowerCase();
    if (name.includes("workshop")) return "/assets/images/workshop/work%20(1).jpeg";
    if (name.includes("hackathon")) return "/assets/images/hackathon/hackathon%201.jpeg";
    if (name.includes("christmas")) return "/assets/images/christmas/christmas%20(1).jpeg";
    if (name.includes("janmasht")) return "/assets/images/janmashtmi/jan%201.jpeg";
    if (name.includes("farewell")) return "/assets/images/farewell/farewell%20(1).jpeg";
    if (name.includes("deepotsav")) return "/assets/images/carousel/deepotsav%201.jpeg";
    if (name.includes("teacher")) return "/assets/images/teacher/teacher%201.jpeg";

    if (event.imageUrl && !event.imageUrl.endsWith(".svg")) {
        return event.imageUrl;
    }
    return null;
}

// Display events on the webpage
function displayEvents(events) {

    eventGrid.innerHTML = "";

    if (events.length === 0) {
        eventGrid.innerHTML = "<p>No events available.</p>";
        return;
    }

    events.forEach(event => {

        const category = (event.category || "").toLowerCase();

        let emoji = "🎉";
        let imageClass = "farewell";

        if (category.includes("technology")) {
            emoji = "💻";
            imageClass = "hackathon";
        } else if (category.includes("cultural")) {
            emoji = "🪔";
            imageClass = "janmashtami";
        } else if (category.includes("celebration")) {
            emoji = "🎓";
            imageClass = "farewell";
        }

        const startDate = new Date(event.startDateTime);
        const formattedDate = startDate.toLocaleDateString(
            "en-IN",
            {
                day: "numeric",
                month: "long",
                year: "numeric"
            }
        );

        const cardImageUrl = resolveEventCardImage(event);
        const mediaContent = cardImageUrl
            ? `<img src="${cardImageUrl}" alt="${event.eventName}">`
            : `<span class="event-emoji">${emoji}</span>`;

        const card = document.createElement("article");
        card.className = "event-card";
        card.dataset.status = event.status.toLowerCase();

        card.innerHTML = `
            <div class="event-image ${imageClass}">
                ${mediaContent}
            </div>

            <div class="event-details">
                <span class="event-category">
                    ${event.category}
                </span>

                <h3>${event.eventName}</h3>

                <p>${event.description}</p>

                <div class="event-meta">
                    <p><strong>Date:</strong> ${formattedDate}</p>
                    <p><strong>Venue:</strong> ${event.venue}</p>
                    <p><strong>Status:</strong> ${event.status}</p>
                </div>

                <a href="/event-details.html?id=${event.id}" class="event-link">
                    View Details →
                </a>
            </div>
        `;

        eventGrid.appendChild(card);
    });

    filterEvents("all events");
}

// Filter events
function filterEvents(selectedCategory) {

    const eventCards = document.querySelectorAll(".event-card");

    eventCards.forEach(card => {

        const eventStatus = card.dataset.status;

        if (
            selectedCategory === "all events" ||
            selectedCategory === eventStatus
        ) {
            card.style.display = "block";
        } else {
            card.style.display = "none";
        }
    });
}

// Category tab functionality
eventTabs.forEach(tab => {

    tab.addEventListener("click", () => {

        eventTabs.forEach(item =>
            item.classList.remove("active")
        );

        tab.classList.add("active");

        const selectedCategory =
            tab.textContent.trim().toLowerCase();

        filterEvents(selectedCategory);
    });
});

// Load events when page opens
loadEvents();
