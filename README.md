# EventHive

**Discover. Participate. Celebrate.**

EventHive is a full-stack campus event management platform built with **Spring Boot**, **Spring Data JPA**, **MySQL**, and a responsive vanilla **HTML / CSS / JavaScript** frontend (including Light & Dark mode support). It provides dedicated portals for **Students**, **Organizers**, and **Administrators**, along with public event discovery and media-rich event detail pages.

---

## Tech Stack

| Layer | Technology |
| --- | --- |
| **Backend** | Java 25, Spring Boot 4.2.0 (`spring-boot-starter-webmvc`, `spring-boot-starter-data-jpa`, `spring-boot-starter-validation`) |
| **Security / Hashing** | `spring-security-crypto` (`BCryptPasswordEncoder`) |
| **Database** | MySQL (`eventhive_db` via `mysql-connector-j`) |
| **Frontend** | Static HTML5, CSS3 (custom properties + dark theme), Vanilla JS (`fetch`, `localStorage`) |
| **Build Tool** | Maven (`mvnw` / `mvnw.cmd`) |

---

## Key Features

### Public Experience
- **Landing Page (`index.html`)**: Hero showcase, platform highlights, featured campus events, About Us section, and responsive navigation bar with persistent **Dark / Light mode** toggle.
- **Explore Events (`events.html`)**: Live event listing fetched from `/api/events` with status tabs (`All Events`, `Upcoming`, `Ongoing`, `Completed`) and real event cover photography.
- **Event Details (`event-details.html`)**: Event-specific schedule, venue, organizer, highlights, main preview banner, and interactive multi-photo gallery.

### Role-Based Portals
- **Student Dashboard (`student-dashboard.html`)**:
  - Browse events with keyword search, category dropdown & quick chips, status filter, date presets (`All Dates`, `Today`, `Next 7 Days`, `This Month`), and sorting.
  - Register for events as **Participant** or **Audience**, switch registration type, or cancel registration (`event_registrations`).
  - View organizer-created **Performances & Acts** under each event and submit `SOLO` / `GROUP` participation requests with notes (`activity_registrations`).
  - Track registration & performance approval statuses (`PENDING`, `ALLOWED` / `APPROVED`, `REJECTED`, `CANCELLED`) and update student profile fields (`rollNumber`, `department`, `yearSemester`, `contactNumber`).
- **Organizer Dashboard (`organizer-dashboard.html`)**:
  - View and edit assigned events (all edits are recorded in `audit_logs` for Admin visibility).
  - Create, open/close, and delete event performances (`activities`) with `SOLO`, `GROUP`, or `BOTH` participation modes, team size bounds, capacity, and eligibility rules.
  - Review student performance participation requests and **Allow** (`APPROVED`), **Reject** (`REJECTED`), or **Delete** requests, as well as manage event-level registrations.
- **Admin Control Center (`admin-dashboard.html`)**:
  - Dedicated `admins` table supporting both manual SQL inserts and dashboard-created admin accounts.
  - Live platform KPIs: total/active students, organizers, events (`Upcoming`, `Ongoing`, `Completed`), confirmed participant/audience seats, cancellations, and admin accounts.
  - Full organizer control: create organizer accounts, assign/reassign organizers to events (`event_organizers`), activate/deactivate, or remove accounts.
  - **Organizer Changes & Audit Trail (`audit_logs`)**: Filterable log tracking event creations, field-level updates, deletions, performance changes, assignments, and registrations.
  - Direct event publishing/deletion, student directory management, and registration overview.

---

## Architecture & Flowcharts

### 1. System Architecture & Role Routing

```mermaid
flowchart TD
    Browser["Browser Frontend (static HTML/CSS/JS)"] -->|"GET / HTTP pages & assets"| Static["Spring Boot Static Resources"]
    Browser -->|"POST /api/users/login & /register"| UserCtrl["UserController"]
    Browser -->|"GET/POST/PUT/DELETE /api/events"| EventCtrl["EventController"]
    Browser -->|"POST/GET/PATCH/DELETE /api/registrations"| RegCtrl["RegistrationController"]
    Browser -->|"GET/POST/PATCH/DELETE /api/organizer/*"| OrgCtrl["OrganizerController"]
    Browser -->|"GET/POST/DELETE /api/performances/*"| PerfCtrl["PerformanceController"]
    Browser -->|"GET/POST/PATCH/DELETE /api/admin/*"| AdminCtrl["AdminController"]

    UserCtrl --> Services["Spring Service Layer + AuditLogService"]
    EventCtrl --> Services
    RegCtrl --> Services
    OrgCtrl --> Services
    PerfCtrl --> Services
    AdminCtrl --> Services

    Services --> JPA["Spring Data JPA Repositories"]
    JPA --> DB[("MySQL: eventhive_db")]
```

### 2. Authentication & Login Redirect Flow

```mermaid
flowchart TD
    Start["User opens login.html"] --> Submit["Submits email + password to POST /api/users/login"]
    Submit --> CheckAdmin{"Found in admins table?"}
    CheckAdmin -- Yes --> VerifyAdmin{"Active & password matches?"}
    VerifyAdmin -- No --> AuthFail["401 Unauthorized / Error Banner"]
    VerifyAdmin -- Yes --> AdminSession["Store ADMIN session + log ADMIN_LOGIN"]
    AdminSession --> AdminDash["Redirect to /admin-dashboard.html"]

    CheckAdmin -- No --> CheckUser{"Found in users table?"}
    CheckUser -- No --> AuthFail
    CheckUser -- Yes --> VerifyUser{"Active & BCrypt matches?"}
    VerifyUser -- No --> AuthFail
    VerifyUser -- Yes --> RoleCheck{"Check user role"}
    RoleCheck -- STUDENT --> StudentDash["Redirect to /student-dashboard.html"]
    RoleCheck -- ORGANIZER --> OrgDash["Redirect to /organizer-dashboard.html"]
```

### 3. Performance Creation & Student Participation Approval Flow

```mermaid
sequenceDiagram
    actor Organizer
    actor Student
    actor Admin
    participant UI as "Dashboards (JS)"
    participant API as "Organizer / Performance APIs"
    participant DB as "MySQL (activities, activity_registrations, audit_logs)"

    Organizer->>UI: Create performance (e.g. Solo Singing)
    UI->>API: POST /api/organizer/{id}/performances
    API->>DB: Insert into activities + log PERFORMANCE_CREATED
    API-->>UI: 200 OK (Performance created)

    Student->>UI: Browse event & click Performances & Acts
    UI->>API: GET /api/performances/event/{eventId}
    API-->>UI: List OPEN performances
    Student->>UI: Submit SOLO/GROUP participation request
    UI->>API: POST /api/performances/request
    API->>DB: Insert PENDING row in activity_registrations + log PERFORMANCE_REQUESTED
    API-->>UI: 200 OK (Pending organizer approval)

    Organizer->>UI: Click Allow or Delete on request
    UI->>API: PATCH /api/organizer/{id}/requests/{reqId} (APPROVED) or DELETE
    API->>DB: Update/Delete activity_registrations + log decision
    API-->>UI: 200 OK

    Admin->>UI: Open Organizer Changes & Audit Log
    UI->>API: GET /api/admin/audit-logs?role=ORGANIZER
    API->>DB: Query audit_logs
    API-->>UI: Full history of organizer actions
```

### 4. Core Database Entity Relationships

```mermaid
erDiagram
    ROLES ||--o{ USERS : assigns
    USERS ||--o{ EVENT_ORGANIZERS : manages
    EVENTS ||--o| EVENT_ORGANIZERS : assigned_to
    EVENT_CATEGORIES ||--o{ EVENTS : categorizes
    EVENTS ||--o{ EVENT_REGISTRATIONS : has
    USERS ||--o{ EVENT_REGISTRATIONS : registers
    EVENTS ||--o{ ACTIVITIES : contains
    ACTIVITIES ||--o{ ACTIVITY_REGISTRATIONS : receives
    USERS ||--o{ ACTIVITY_REGISTRATIONS : submits
    ADMINS {
        bigint id PK
        varchar full_name
        varchar email UK
        varchar password
        tinyint active
        datetime created_at
        datetime last_login_at
    }
    AUDIT_LOGS {
        bigint id PK
        bigint actor_id
        varchar actor_name
        varchar actor_role
        varchar action
        varchar target_type
        bigint target_id
        varchar target_name
        varchar details
        datetime created_at
    }
```

---

## Project Structure

```text
eventhive/
├── .mvn/wrapper/
├── pom.xml
├── mvnw / mvnw.cmd
└── src/
    ├── main/
    │   ├── java/com/eventhive/eventhive/
    │   │   ├── EventhiveApplication.java
    │   │   ├── controller/
    │   │   │   ├── AdminController.java
    │   │   │   ├── EventController.java
    │   │   │   ├── OrganizerController.java
    │   │   │   ├── PerformanceController.java
    │   │   │   ├── RegistrationController.java
    │   │   │   └── UserController.java
    │   │   ├── entity/
    │   │   │   ├── Activity.java
    │   │   │   ├── ActivityRegistration.java
    │   │   │   ├── Admin.java
    │   │   │   ├── AuditLog.java
    │   │   │   ├── Event.java
    │   │   │   ├── EventCategory.java
    │   │   │   ├── EventOrganizer.java
    │   │   │   ├── EventRegistration.java
    │   │   │   ├── Role.java
    │   │   │   └── User.java
    │   │   ├── repository/
    │   │   │   ├── ActivityRegistrationRepository.java
    │   │   │   ├── ActivityRepository.java
    │   │   │   ├── AdminRepository.java
    │   │   │   ├── AuditLogRepository.java
    │   │   │   ├── EventCategoryRepository.java
    │   │   │   ├── EventOrganizerRepository.java
    │   │   │   ├── EventRegistrationRepository.java
    │   │   │   ├── EventRepository.java
    │   │   │   ├── RoleRepository.java
    │   │   │   └── UserRepository.java
    │   │   └── service/
    │   │       ├── AdminService.java
    │   │       ├── AuditLogService.java
    │   │       ├── EventService.java
    │   │       ├── OrganizerService.java
    │   │       ├── RegistrationService.java
    │   │       └── UserService.java
    │   └── resources/
    │       ├── application.properties
    │       └── static/
    │           ├── index.html
    │           ├── events.html
    │           ├── event-details.html
    │           ├── login.html
    │           ├── signup.html
    │           ├── student-dashboard.html
    │           ├── organizer-dashboard.html
    │           ├── admin-dashboard.html
    │           └── assets/
    │               ├── css/ (style.css, events.css, auth.css, nav-auth.css, student-dashboard.css, organizer-dashboard.css, admin-dashboard.css)
    │               ├── js/  (main.js, auth.js, login.js, signup.js, events.js, event-details.js, student-dashboard.js, organizer-dashboard.js, admin-dashboard.js)
    │               ├── images/ (carousel, christmas, events, farewell, hackathon, janmashtmi, teacher, workshop)
    │               └── gifs/ (catgif.webp)
    └── test/java/com/eventhive/eventhive/
        └── EventhiveApplicationTests.java
```

---

## REST API Overview

| Domain | Endpoints |
| --- | --- |
| **Auth & Profile (`/api/users`)** | `POST /register`, `POST /login`, `GET /{id}`, `PUT /{id}/profile` |
| **Events (`/api/events`)** | `GET /`, `GET /search`, `GET /categories`, `GET /{id}`, `POST /`, `PUT /{id}`, `DELETE /{id}` |
| **Event Registrations (`/api/registrations`)** | `GET /student/{studentId}`, `POST /`, `PATCH /{registrationId}/type`, `DELETE /{registrationId}` |
| **Performances (`/api/performances`)** | `GET /event/{eventId}`, `GET /student/{studentId}`, `POST /request`, `DELETE /request/{requestId}` |
| **Organizer (`/api/organizer`)** | `GET /{organizerId}/dashboard`, `POST /{organizerId}/performances`, `PATCH /{organizerId}/performances/{activityId}/status`, `DELETE /{organizerId}/performances/{activityId}`, `PATCH /{organizerId}/requests/{requestId}`, `DELETE /{organizerId}/requests/{requestId}`, `DELETE /{organizerId}/event-registrations/{regId}` |
| **Admin (`/api/admin`)** | `GET /overview`, `GET/POST /organizers`, `POST /events/{eventId}/assign-organizer`, `GET /students`, `PATCH /users/{userId}/status`, `DELETE /users/{userId}`, `GET/POST /events`, `DELETE /events/{eventId}`, `GET /registrations`, `GET /audit-logs`, `GET/POST /admins` |

---

## Getting Started

### 1. Prerequisites
- **Java 25**
- **MySQL Server** running on `localhost:3306` with database `eventhive_db`

### 2. Configure Database
Check `src/main/resources/application.properties`:
```properties
spring.application.name=eventhive

spring.datasource.url=jdbc:mysql://localhost:3306/eventhive_db
spring.datasource.username=root
spring.datasource.password=1234
spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver

spring.jpa.hibernate.ddl-auto=update
spring.jpa.show-sql=true
spring.jpa.properties.hibernate.format_sql=true
```
Update `spring.datasource.username` and `spring.datasource.password` to match your local MySQL credentials.

### 3. Add an Admin Account (Optional Manual SQL)
You can insert an admin directly into the `admins` table in MySQL (plain-text or BCrypt-hashed passwords are both supported at login):
```sql
USE eventhive_db;
INSERT INTO admins (full_name, email, password)
VALUES ('Your Name', 'admin@eventhive.edu', 'yourpassword');
```

### 4. Run the Application
On Windows:
```powershell
.\mvnw.cmd spring-boot:run
```
On macOS/Linux:
```bash
./mvnw spring-boot:run
```

Then open in your browser:
- Home: `http://localhost:8080/index.html`
- Explore Events: `http://localhost:8080/events.html`
- Login: `http://localhost:8080/login.html`
- Sign Up (`STUDENT` / `ORGANIZER`): `http://localhost:8080/signup.html`

> **Note:** Because EventHive uses a Spring Boot backend and MySQL database, it cannot be deployed purely on static hosts like GitHub Pages; deploy using a Java/Docker-capable host (such as Railway, Render, Fly.io, or a VPS) connected to a MySQL instance.
