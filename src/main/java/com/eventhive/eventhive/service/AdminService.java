package com.eventhive.eventhive.service;

import com.eventhive.eventhive.entity.Admin;
import com.eventhive.eventhive.entity.AuditLog;
import com.eventhive.eventhive.entity.Event;
import com.eventhive.eventhive.entity.EventOrganizer;
import com.eventhive.eventhive.entity.EventRegistration;
import com.eventhive.eventhive.entity.Role;
import com.eventhive.eventhive.entity.User;
import com.eventhive.eventhive.repository.AdminRepository;
import com.eventhive.eventhive.repository.AuditLogRepository;
import com.eventhive.eventhive.repository.EventOrganizerRepository;
import com.eventhive.eventhive.repository.EventRegistrationRepository;
import com.eventhive.eventhive.repository.EventRepository;
import com.eventhive.eventhive.repository.RoleRepository;
import com.eventhive.eventhive.repository.UserRepository;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;

@Service
public class AdminService {

    private final AdminRepository adminRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final EventRepository eventRepository;
    private final EventService eventService;
    private final EventRegistrationRepository registrationRepository;
    private final EventOrganizerRepository eventOrganizerRepository;
    private final AuditLogRepository auditLogRepository;
    private final AuditLogService auditLogService;
    private final BCryptPasswordEncoder passwordEncoder;

    public AdminService(AdminRepository adminRepository,
                        UserRepository userRepository,
                        RoleRepository roleRepository,
                        EventRepository eventRepository,
                        EventService eventService,
                        EventRegistrationRepository registrationRepository,
                        EventOrganizerRepository eventOrganizerRepository,
                        AuditLogRepository auditLogRepository,
                        AuditLogService auditLogService) {
        this.adminRepository = adminRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.eventRepository = eventRepository;
        this.eventService = eventService;
        this.registrationRepository = registrationRepository;
        this.eventOrganizerRepository = eventOrganizerRepository;
        this.auditLogRepository = auditLogRepository;
        this.auditLogService = auditLogService;
        this.passwordEncoder = new BCryptPasswordEncoder();
    }

    public Optional<Admin> authenticateAdmin(String email, String rawPassword) {
        if (email == null || rawPassword == null) {
            return Optional.empty();
        }
        Optional<Admin> found = adminRepository.findByEmailIgnoreCase(email.trim());
        if (found.isEmpty()) {
            return Optional.empty();
        }
        Admin admin = found.get();
        if (Boolean.FALSE.equals(admin.getActive())) {
            throw new RuntimeException("Admin account is deactivated.");
        }

        String stored = admin.getPassword();
        boolean matches = isBcryptHash(stored)
                ? passwordEncoder.matches(rawPassword, stored)
                : rawPassword.equals(stored);

        if (!matches) {
            throw new RuntimeException("Invalid password!");
        }

        admin.setLastLoginAt(LocalDateTime.now());
        adminRepository.save(admin);

        auditLogService.log(
                admin.getId(),
                admin.getFullName(),
                admin.getEmail(),
                "ADMIN",
                "ADMIN_LOGIN",
                "ADMIN",
                admin.getId(),
                admin.getEmail(),
                "Signed in to Admin Control Center"
        );
        return Optional.of(admin);
    }

    private boolean isBcryptHash(String value) {
        return value != null && (value.startsWith("$2a$") || value.startsWith("$2b$") || value.startsWith("$2y$"));
    }

    public Map<String, Object> getOverview() {
        List<Event> events = eventService.getAllEvents();

        long upcoming = events.stream().filter(e -> "Upcoming".equalsIgnoreCase(e.getStatus())).count();
        long ongoing = events.stream().filter(e -> "Ongoing".equalsIgnoreCase(e.getStatus())).count();
        long completed = events.stream().filter(e -> "Completed".equalsIgnoreCase(e.getStatus())).count();

        Map<String, Map<String, Long>> catStatsMap = new LinkedHashMap<>();
        for (Event event : events) {
            String cat = event.getCategory() != null ? event.getCategory() : "OTHER";
            catStatsMap.putIfAbsent(cat, new LinkedHashMap<>(Map.of("eventCount", 0L, "registrationCount", 0L)));
            Map<String, Long> stats = catStatsMap.get(cat);
            stats.put("eventCount", stats.get("eventCount") + 1);
            stats.put("registrationCount", stats.get("registrationCount") + event.getConfirmedCount());
        }

        List<Map<String, Object>> categoryBreakdown = catStatsMap.entrySet().stream()
                .map(entry -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("category", entry.getKey());
                    item.put("eventCount", entry.getValue().get("eventCount"));
                    item.put("registrationCount", entry.getValue().get("registrationCount"));
                    return item;
                })
                .toList();

        Map<String, Object> overview = new LinkedHashMap<>();
        overview.put("totalStudents", userRepository.countByRoleRefNameIgnoreCase("STUDENT"));
        overview.put("activeStudents", userRepository.countByRoleRefNameIgnoreCaseAndActiveTrue("STUDENT"));
        overview.put("totalOrganizers", userRepository.countByRoleRefNameIgnoreCase("ORGANIZER"));
        overview.put("activeOrganizers", userRepository.countByRoleRefNameIgnoreCaseAndActiveTrue("ORGANIZER"));
        overview.put("totalAdmins", adminRepository.count());
        overview.put("totalEvents", (long) events.size());
        overview.put("upcomingEvents", upcoming);
        overview.put("ongoingEvents", ongoing);
        overview.put("completedEvents", completed);
        overview.put("totalRegistrations", registrationRepository.countByStatus("CONFIRMED"));
        overview.put("totalParticipants", registrationRepository.countByRegistrationTypeAndStatus("PARTICIPANT", "CONFIRMED"));
        overview.put("totalAudience", registrationRepository.countByRegistrationTypeAndStatus("AUDIENCE", "CONFIRMED"));
        overview.put("cancelledRegistrations", registrationRepository.countByStatus("CANCELLED"));
        overview.put("categoryBreakdown", categoryBreakdown);
        overview.put("recentLogs", auditLogRepository.findTop100ByOrderByCreatedAtDescIdDesc().stream().limit(10).toList());
        return overview;
    }

    public List<Map<String, Object>> getOrganizers() {
        List<User> organizers = userRepository.findByRoleRefNameIgnoreCaseOrderByIdDesc("ORGANIZER");
        return organizers.stream().map(org -> {
            List<EventOrganizer> assignments = eventOrganizerRepository.findByOrganizerId(org.getId());
            List<Map<String, Object>> assignedEvents = assignments.stream()
                    .map(a -> {
                        Map<String, Object> m = new LinkedHashMap<>();
                        m.put("eventId", a.getEvent().getId());
                        m.put("eventName", a.getEvent().getEventName());
                        m.put("status", a.getEvent().getStatus());
                        return m;
                    })
                    .toList();

            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", org.getId());
            map.put("fullName", org.getFullName());
            map.put("email", org.getEmail());
            map.put("department", org.getDepartment() != null ? org.getDepartment() : "");
            map.put("contactNumber", org.getContactNumber() != null ? org.getContactNumber() : "");
            map.put("active", Boolean.TRUE.equals(org.getActive()));
            map.put("assignedEventsCount", assignedEvents.size());
            map.put("assignedEvents", assignedEvents);
            map.put("changesCount", auditLogRepository.countByActorId(org.getId()));
            return map;
        }).toList();
    }

    public Map<String, Object> createOrganizer(String fullName,
                                               String email,
                                               String password,
                                               String department,
                                               String contactNumber,
                                               String adminActor) {
        if (fullName == null || fullName.isBlank() || email == null || email.isBlank() || password == null || password.isBlank()) {
            throw new RuntimeException("Full name, email, and password are required.");
        }
        if (userRepository.existsByEmail(email.trim())) {
            throw new RuntimeException("Email is already registered!");
        }
        Role orgRole = roleRepository.findByNameIgnoreCase("ORGANIZER")
                .orElseThrow(() -> new RuntimeException("ORGANIZER role missing."));

        User organizer = new User();
        organizer.setFullName(fullName.trim());
        organizer.setEmail(email.trim());
        organizer.setPassword(passwordEncoder.encode(password));
        organizer.setDepartment(blankToNull(department));
        organizer.setContactNumber(blankToNull(contactNumber));
        organizer.setRoleRef(orgRole);
        organizer.setRole("ORGANIZER");
        organizer.setActive(true);

        User saved = userRepository.save(organizer);

        auditLogService.log(
                null,
                safeActor(adminActor),
                null,
                "ADMIN",
                "ORGANIZER_CREATED",
                "ORGANIZER",
                saved.getId(),
                saved.getFullName(),
                "Created organizer account (" + saved.getEmail() + ")"
        );

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("message", "Organizer created successfully!");
        res.put("id", saved.getId());
        res.put("fullName", saved.getFullName());
        res.put("email", saved.getEmail());
        return res;
    }

    public Map<String, Object> assignOrganizerToEvent(Long eventId, Long organizerId, String adminActor) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new RuntimeException("Event not found."));
        User organizer = userRepository.findById(organizerId)
                .orElseThrow(() -> new RuntimeException("Organizer not found."));

        if (!"ORGANIZER".equalsIgnoreCase(organizer.getRole())) {
            throw new RuntimeException("Selected user is not an organizer.");
        }

        EventOrganizer assignment = eventOrganizerRepository.findByEventId(eventId)
                .orElseGet(EventOrganizer::new);
        assignment.setEvent(event);
        assignment.setOrganizer(organizer);
        assignment.setAssignedAt(LocalDateTime.now());
        eventOrganizerRepository.save(assignment);

        event.setOrganizerName(organizer.getFullName());
        eventRepository.save(event);

        auditLogService.log(
                null,
                safeActor(adminActor),
                null,
                "ADMIN",
                "ORGANIZER_ASSIGNED",
                "EVENT",
                event.getId(),
                event.getEventName(),
                "Assigned organizer " + organizer.getFullName() + " (" + organizer.getEmail() + ")"
        );

        return Map.of(
                "message", "Assigned " + organizer.getFullName() + " to " + event.getEventName() + ".",
                "eventId", event.getId(),
                "organizerId", organizer.getId(),
                "organizerName", organizer.getFullName()
        );
    }

    public List<Map<String, Object>> getStudents() {
        List<User> students = userRepository.findByRoleRefNameIgnoreCaseOrderByIdDesc("STUDENT");
        return students.stream().map(student -> {
            long confirmed = registrationRepository.countByStudentIdAndStatus(student.getId(), "CONFIRMED");
            long participant = registrationRepository.countByStudentIdAndRegistrationTypeAndStatus(
                    student.getId(), "PARTICIPANT", "CONFIRMED");
            long audience = registrationRepository.countByStudentIdAndRegistrationTypeAndStatus(
                    student.getId(), "AUDIENCE", "CONFIRMED");

            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", student.getId());
            map.put("fullName", student.getFullName());
            map.put("email", student.getEmail());
            map.put("rollNumber", student.getRollNumber() != null ? student.getRollNumber() : "");
            map.put("department", student.getDepartment() != null ? student.getDepartment() : "");
            map.put("yearSemester", student.getYearSemester() != null ? student.getYearSemester() : "");
            map.put("contactNumber", student.getContactNumber() != null ? student.getContactNumber() : "");
            map.put("active", Boolean.TRUE.equals(student.getActive()));
            map.put("confirmedRegistrations", confirmed);
            map.put("participantCount", participant);
            map.put("audienceCount", audience);
            return map;
        }).toList();
    }

    public Map<String, Object> toggleUserStatus(Long userId, boolean active, String adminActor) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found."));
        user.setActive(active);
        userRepository.save(user);

        String roleName = user.getRole() != null ? user.getRole() : "USER";
        auditLogService.log(
                null,
                safeActor(adminActor),
                null,
                "ADMIN",
                active ? "USER_ACTIVATED" : "USER_DEACTIVATED",
                roleName,
                user.getId(),
                user.getFullName(),
                (active ? "Activated " : "Deactivated ") + roleName.toLowerCase() + " (" + user.getEmail() + ")"
        );

        return Map.of(
                "message", user.getFullName() + (active ? " activated." : " deactivated."),
                "id", user.getId(),
                "active", active
        );
    }

    public Map<String, Object> deleteUser(Long userId, String adminActor) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found."));
        String name = user.getFullName();
        String email = user.getEmail();
        String roleName = user.getRole() != null ? user.getRole() : "USER";
        userRepository.delete(user);

        auditLogService.log(
                null,
                safeActor(adminActor),
                null,
                "ADMIN",
                "USER_DELETED",
                roleName,
                userId,
                name,
                "Removed " + roleName.toLowerCase() + " account (" + email + ")"
        );

        return Map.of("message", "Removed user " + name + ".");
    }

    public List<Map<String, Object>> getEventsWithAssignment() {
        return eventService.getAllEvents().stream().map(event -> {
            Optional<EventOrganizer> assigned = eventOrganizerRepository.findByEventId(event.getId());
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", event.getId());
            map.put("eventName", event.getEventName());
            map.put("description", event.getDescription());
            map.put("categoryId", event.getCategoryId());
            map.put("category", event.getCategory());
            map.put("venue", event.getVenue());
            map.put("imageUrl", event.getImageUrl());
            map.put("startDateTime", event.getStartDateTime());
            map.put("endDateTime", event.getEndDateTime());
            map.put("registrationDeadline", event.getRegistrationDeadline());
            map.put("maxCapacity", event.getMaxCapacity());
            map.put("organizerName", event.getOrganizerName());
            map.put("status", event.getStatus());
            map.put("registrationOpen", event.isRegistrationOpen());
            map.put("confirmedCount", event.getConfirmedCount());
            map.put("participantCount", event.getParticipantCount());
            map.put("audienceCount", event.getAudienceCount());
            map.put("assignedOrganizerId", assigned.map(a -> a.getOrganizer().getId()).orElse(null));
            map.put("assignedOrganizerName", assigned.map(a -> a.getOrganizer().getFullName()).orElse(null));
            return map;
        }).toList();
    }

    public List<Map<String, Object>> getAllRegistrations() {
        return registrationRepository.findAllByOrderByRegisteredAtDesc().stream().map(reg -> {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", reg.getId());
            map.put("eventId", reg.getEvent().getId());
            map.put("eventName", reg.getEvent().getEventName());
            map.put("category", reg.getEvent().getCategory());
            map.put("studentId", reg.getStudent().getId());
            map.put("studentName", reg.getStudent().getFullName());
            map.put("studentEmail", reg.getStudent().getEmail());
            map.put("rollNumber", reg.getStudent().getRollNumber() != null ? reg.getStudent().getRollNumber() : "");
            map.put("registrationType", reg.getRegistrationType());
            map.put("status", reg.getStatus());
            map.put("registeredAt", reg.getRegisteredAt());
            map.put("cancelledAt", reg.getCancelledAt());
            return map;
        }).toList();
    }

    public List<AuditLog> getAuditLogs(String roleFilter) {
        return auditLogService.getLogs(roleFilter);
    }

    public List<Admin> getAdmins() {
        return adminRepository.findAll();
    }

    public Map<String, Object> createAdmin(String fullName, String email, String password, String adminActor) {
        if (email == null || email.isBlank() || password == null || password.isBlank()) {
            throw new RuntimeException("Email and password are required.");
        }
        if (adminRepository.existsByEmailIgnoreCase(email.trim())) {
            throw new RuntimeException("An admin with this email already exists.");
        }
        Admin admin = new Admin();
        admin.setFullName((fullName == null || fullName.isBlank()) ? "Platform Admin" : fullName.trim());
        admin.setEmail(email.trim());
        admin.setPassword(passwordEncoder.encode(password));
        admin.setActive(true);
        Admin saved = adminRepository.save(admin);

        auditLogService.log(
                null,
                safeActor(adminActor),
                null,
                "ADMIN",
                "ADMIN_CREATED",
                "ADMIN",
                saved.getId(),
                saved.getFullName(),
                "Added admin account (" + saved.getEmail() + ")"
        );

        return Map.of(
                "message", "Admin added successfully!",
                "id", saved.getId(),
                "fullName", saved.getFullName(),
                "email", saved.getEmail()
        );
    }

    private String safeActor(String actor) {
        return (actor == null || actor.isBlank()) ? "Platform Admin" : actor.trim();
    }

    private String blankToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
