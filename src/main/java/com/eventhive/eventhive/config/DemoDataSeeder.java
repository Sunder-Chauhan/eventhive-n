package com.eventhive.eventhive.config;

import com.eventhive.eventhive.entity.*;
import com.eventhive.eventhive.repository.*;
import com.eventhive.eventhive.service.AuditLogService;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Populates an embedded H2 database when running under the {@code demo} profile
 * so the application can be hosted and evaluated without external MySQL setup.
 */
@Component
@Profile("demo")
public class DemoDataSeeder implements CommandLineRunner {

    private final JdbcTemplate jdbcTemplate;
    private final RoleRepository roleRepository;
    private final EventCategoryRepository categoryRepository;
    private final AdminRepository adminRepository;
    private final UserRepository userRepository;
    private final EventRepository eventRepository;
    private final EventOrganizerRepository eventOrganizerRepository;
    private final ActivityRepository activityRepository;
    private final EventRegistrationRepository eventRegistrationRepository;
    private final ActivityRegistrationRepository activityRegistrationRepository;
    private final AuditLogService auditLogService;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public DemoDataSeeder(JdbcTemplate jdbcTemplate,
                          RoleRepository roleRepository,
                          EventCategoryRepository categoryRepository,
                          AdminRepository adminRepository,
                          UserRepository userRepository,
                          EventRepository eventRepository,
                          EventOrganizerRepository eventOrganizerRepository,
                          ActivityRepository activityRepository,
                          EventRegistrationRepository eventRegistrationRepository,
                          ActivityRegistrationRepository activityRegistrationRepository,
                          AuditLogService auditLogService) {
        this.jdbcTemplate = jdbcTemplate;
        this.roleRepository = roleRepository;
        this.categoryRepository = categoryRepository;
        this.adminRepository = adminRepository;
        this.userRepository = userRepository;
        this.eventRepository = eventRepository;
        this.eventOrganizerRepository = eventOrganizerRepository;
        this.activityRepository = activityRepository;
        this.eventRegistrationRepository = eventRegistrationRepository;
        this.activityRegistrationRepository = activityRegistrationRepository;
        this.auditLogService = auditLogService;
    }

    @Override
    public void run(String... args) {
        ensureH2TimestampDefaults();
        seedRoles();
        seedCategories();
        seedAdmins();

        if (userRepository.count() == 0 && eventRepository.count() == 0) {
            seedUsersEventsAndActivity();
        }
    }

    private void ensureH2TimestampDefaults() {
        // Admin and Activity map DB-managed audit timestamps with insertable=false, nullable=false.
        List<String> statements = List.of(
                "ALTER TABLE admins ALTER COLUMN created_at SET DEFAULT CURRENT_TIMESTAMP",
                "ALTER TABLE activities ALTER COLUMN created_at SET DEFAULT CURRENT_TIMESTAMP",
                "ALTER TABLE activities ALTER COLUMN updated_at SET DEFAULT CURRENT_TIMESTAMP"
        );
        for (String sql : statements) {
            jdbcTemplate.execute(sql);
        }
    }

    private void seedRoles() {
        if (roleRepository.count() > 0) {
            return;
        }
        roleRepository.save(createRole("STUDENT", "Campus student participant and attendee"));
        roleRepository.save(createRole("ORGANIZER", "Event organizer managing events and performances"));
    }

    private void seedCategories() {
        if (categoryRepository.count() > 0) {
            return;
        }
        categoryRepository.save(createCategory(
                "TECHNOLOGY", "technology", "Hackathons, coding sprints, and technical workshops",
                "/assets/images/events/hackathon-banner.svg", 1));
        categoryRepository.save(createCategory(
                "CULTURAL", "cultural", "Traditional festivals, music, dance, and arts showcases",
                "/assets/images/events/deepotsav-banner.svg", 2));
        categoryRepository.save(createCategory(
                "CELEBRATION", "celebration", "Campus milestones, farewells, and tribute ceremonies",
                "/assets/images/events/farewell-banner.svg", 3));
        categoryRepository.save(createCategory(
                "FESTIVAL", "festival", "Seasonal campus festivals and community gatherings",
                "/assets/images/events/christmas-banner.svg", 4));
    }

    private void seedAdmins() {
        if (adminRepository.count() > 0) {
            return;
        }
        Admin admin = new Admin();
        admin.setFullName("Platform Admin");
        admin.setEmail("admin@eventhive.edu");
        admin.setPassword(passwordEncoder.encode("Admin@123"));
        admin.setActive(true);
        adminRepository.save(admin);
    }

    private void seedUsersEventsAndActivity() {
        Role organizerRole = roleRepository.findByNameIgnoreCase("ORGANIZER").orElseThrow();
        Role studentRole = roleRepository.findByNameIgnoreCase("STUDENT").orElseThrow();

        User organizer = createUser(
                "Priya Sharma", "organizer@eventhive.edu", "Organizer@123",
                null, "Cultural & Technical Committee", null, "9876543210", organizerRole);
        User studentOne = createUser(
                "Aarav Patel", "student@eventhive.edu", "Student@123",
                "CS2024015", "Computer Science", "Sem 5", "9876501234", studentRole);
        User studentTwo = createUser(
                "Ananya Verma", "ananya@eventhive.edu", "Student@123",
                "IT2024022", "Information Technology", "Sem 5", "9876505678", studentRole);

        userRepository.saveAll(List.of(organizer, studentOne, studentTwo));

        LocalDateTime now = LocalDateTime.now().withSecond(0).withNano(0);

        Event farewell = createEvent(
                "Farewell Party",
                "A heartfelt send-off evening celebrating the memories, friendships, and achievements of the graduating batch before they step into new beginnings.",
                3L, "CELEBRATION", "/assets/images/events/farewell-banner.svg",
                now.plusDays(10).withHour(17).withMinute(30),
                now.plusDays(10).withHour(21).withMinute(30),
                now.minusDays(5), now.plusDays(9),
                180, "Main Campus Auditorium", organizer.getFullName());

        Event christmas = createEvent(
                "Christmas Celebration",
                "Celebrate the winter season with campus carols, festive tree lighting, Secret Santa exchanges, themed stalls, and warm acoustic performances.",
                4L, "FESTIVAL", "/assets/images/events/christmas-banner.svg",
                now.plusDays(18).withHour(16).withMinute(0),
                now.plusDays(18).withHour(20).withMinute(30),
                now.minusDays(3), now.plusDays(17),
                200, "Central Courtyard & Lawn", organizer.getFullName());

        Event workshop = createEvent(
                "Winter AI & Web Workshop",
                "Hands-on technical workshop covering modern web architectures, REST APIs, and applied AI tools for student builders.",
                1L, "TECHNOLOGY", "/assets/images/events/hackathon-banner.svg",
                now.minusHours(1),
                now.plusHours(3),
                now.minusDays(7), now.plusHours(2),
                80, "Innovation Center Lab 2", organizer.getFullName());

        Event hackathon = createEvent(
                "Hackathon 2K26",
                "A high-energy coding and product-building sprint bringing together developers, designers, and problem-solvers to turn bold ideas into working prototypes.",
                1L, "TECHNOLOGY", "/assets/images/events/hackathon-banner.svg",
                now.plusDays(25).withHour(9).withMinute(0),
                now.plusDays(25).withHour(21).withMinute(0),
                now.minusDays(2), now.plusDays(23),
                120, "Innovation Center & Tech Labs", organizer.getFullName());

        Event deepotsav = createEvent(
                "Deepotsav",
                "An illuminated campus evening celebrating traditions, creativity, and togetherness with thousands of diyas, rangoli artistry, and cultural showcases.",
                2L, "CULTURAL", "/assets/images/events/deepotsav-banner.svg",
                now.minusDays(30).withHour(17).withMinute(0),
                now.minusDays(30).withHour(21).withMinute(0),
                now.minusDays(45), now.minusDays(31),
                250, "Heritage Quadrangle", "Fine Arts & Cultural Society");

        Event janmashtami = createEvent(
                "Janmashtami Celebration",
                "Experience the vibrancy of campus traditions through devotional music, classical dance performances, Dahi Handi celebrations, and community festivities.",
                2L, "CULTURAL", "/assets/images/events/janmashtami-banner.svg",
                now.minusDays(60).withHour(16).withMinute(30),
                now.minusDays(60).withHour(20).withMinute(30),
                now.minusDays(75), now.minusDays(61),
                200, "Open Air Amphitheatre", "Cultural Heritage Club");

        Event teachersDay = createEvent(
                "Teachers' Day",
                "A special campus tribute dedicated to appreciating our professors and mentors for their guidance, encouragement, and lasting impact.",
                3L, "CELEBRATION", "/assets/images/events/teachers-day-banner.svg",
                now.minusDays(90).withHour(11).withMinute(0),
                now.minusDays(90).withHour(14).withMinute(30),
                now.minusDays(105), now.minusDays(91),
                150, "Seminar Hall & Main Auditorium", "Student Representative Council");

        eventRepository.saveAll(List.of(
                farewell, christmas, workshop, hackathon, deepotsav, janmashtami, teachersDay));

        for (Event assigned : List.of(farewell, christmas, workshop, hackathon)) {
            EventOrganizer link = new EventOrganizer();
            link.setEvent(assigned);
            link.setOrganizer(organizer);
            link.setAssignedAt(now.minusDays(4));
            eventOrganizerRepository.save(link);
        }

        Activity acoustic = createActivity(
                farewell, "Acoustic Tribute Band",
                "Live unplugged music performance dedicating classic campus songs to the graduating class.",
                "BOTH", 12, 1, 5, now.plusDays(8),
                "Open to all registered students; 5-minute soundcheck required.");
        Activity rampWalk = createActivity(
                farewell, "Senior Ramp Walk & Titles",
                "Stage showcase and title awards presentation for final-year participants.",
                "SOLO", 25, 1, 1, now.plusDays(8),
                "Open to participating students registered for Farewell Party.");
        Activity carolChoir = createActivity(
                christmas, "Winter Carol Choir",
                "Group vocal performance and festive medley at the courtyard tree lighting.",
                "GROUP", 10, 3, 8, now.plusDays(16),
                "Groups of 3 to 8 students.");

        activityRepository.saveAll(List.of(acoustic, rampWalk, carolChoir));

        EventRegistration regOne = createEventRegistration(farewell, studentOne, "PARTICIPANT", now.minusDays(2));
        EventRegistration regTwo = createEventRegistration(christmas, studentOne, "AUDIENCE", now.minusDays(1));
        EventRegistration regThree = createEventRegistration(hackathon, studentTwo, "PARTICIPANT", now.minusDays(1));
        eventRegistrationRepository.saveAll(List.of(regOne, regTwo, regThree));

        ActivityRegistration perfReq = new ActivityRegistration();
        perfReq.setActivity(acoustic);
        perfReq.setStudent(studentOne);
        perfReq.setParticipationMode("SOLO");
        perfReq.setStatus("PENDING");
        perfReq.setNotes("Acoustic guitar and vocal medley (4 mins)");
        perfReq.setRegisteredAt(now.minusHours(12));
        activityRegistrationRepository.save(perfReq);

        auditLogService.log(
                null, "Platform Admin", "admin@eventhive.edu", "ADMIN",
                "DEMO_INITIALIZED", "SYSTEM", null, "EventHive Demo",
                "Initialized demo database with sample campus events, organizers, and registrations");
        auditLogService.log(
                organizer.getId(), organizer.getFullName(), organizer.getEmail(), "ORGANIZER",
                "PERFORMANCE_CREATED", "ACTIVITY", acoustic.getId(), acoustic.getName(),
                "Published performance slot for Farewell Party");
    }

    private Role createRole(String name, String description) {
        Role role = new Role();
        role.setName(name);
        role.setDescription(description);
        return role;
    }

    private EventCategory createCategory(String name, String slug, String description,
                                         String placeholderImage, int displayOrder) {
        EventCategory category = new EventCategory();
        category.setName(name);
        category.setSlug(slug);
        category.setDescription(description);
        category.setPlaceholderImage(placeholderImage);
        category.setDisplayOrder(displayOrder);
        return category;
    }

    private User createUser(String fullName, String email, String rawPassword,
                            String rollNumber, String department, String yearSemester,
                            String contactNumber, Role role) {
        User user = new User();
        user.setFullName(fullName);
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(rawPassword));
        user.setRollNumber(rollNumber);
        user.setDepartment(department);
        user.setYearSemester(yearSemester);
        user.setContactNumber(contactNumber);
        user.setRoleRef(role);
        user.setRole(role.getName());
        user.setActive(true);
        return user;
    }

    private Event createEvent(String name, String description, Long categoryId, String category,
                              String imageUrl, LocalDateTime start, LocalDateTime end,
                              LocalDateTime regStart, LocalDateTime regDeadline,
                              int maxCapacity, String venue, String organizerName) {
        Event event = new Event();
        event.setEventName(name);
        event.setDescription(description);
        event.setCategoryId(categoryId);
        event.setCategory(category);
        event.setImageUrl(imageUrl);
        event.setStartDateTime(start);
        event.setEndDateTime(end);
        event.setRegistrationStart(regStart);
        event.setRegistrationDeadline(regDeadline);
        event.setMaxCapacity(maxCapacity);
        event.setVenue(venue);
        event.setOrganizerName(organizerName);
        return event;
    }

    private Activity createActivity(Event event, String name, String description,
                                    String participationType, int maxCapacity,
                                    int minTeamSize, int maxTeamSize,
                                    LocalDateTime deadline, String eligibility) {
        Activity activity = new Activity();
        activity.setEvent(event);
        activity.setName(name);
        activity.setDescription(description);
        activity.setParticipationType(participationType);
        activity.setMaxCapacity(maxCapacity);
        activity.setMinTeamSize(minTeamSize);
        activity.setMaxTeamSize(maxTeamSize);
        activity.setRegistrationDeadline(deadline);
        activity.setEligibilityCriteria(eligibility);
        activity.setStatus("OPEN");
        activity.setDeleted(false);
        return activity;
    }

    private EventRegistration createEventRegistration(Event event, User student,
                                                      String registrationType, LocalDateTime registeredAt) {
        EventRegistration registration = new EventRegistration();
        registration.setEvent(event);
        registration.setStudent(student);
        registration.setRegistrationType(registrationType);
        registration.setStatus("CONFIRMED");
        registration.setRegisteredAt(registeredAt);
        return registration;
    }
}
