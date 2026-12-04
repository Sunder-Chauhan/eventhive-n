package com.eventhive.eventhive.controller;

import com.eventhive.eventhive.entity.Admin;
import com.eventhive.eventhive.entity.AuditLog;
import com.eventhive.eventhive.entity.Event;
import com.eventhive.eventhive.service.AdminService;
import com.eventhive.eventhive.service.AuditLogService;
import com.eventhive.eventhive.service.EventService;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@CrossOrigin(origins = "*")
public class AdminController {

    private final AdminService adminService;
    private final EventService eventService;
    private final AuditLogService auditLogService;

    public AdminController(AdminService adminService,
                           EventService eventService,
                           AuditLogService auditLogService) {
        this.adminService = adminService;
        this.eventService = eventService;
        this.auditLogService = auditLogService;
    }

    @GetMapping("/overview")
    public Map<String, Object> getOverview() {
        return adminService.getOverview();
    }

    @GetMapping("/organizers")
    public List<Map<String, Object>> getOrganizers() {
        return adminService.getOrganizers();
    }

    @PostMapping("/organizers")
    public ResponseEntity<?> createOrganizer(
            @RequestBody CreateUserRequest request,
            @RequestHeader(value = "X-Actor-Name", required = false) String actorName
    ) {
        try {
            return ResponseEntity.ok(adminService.createOrganizer(
                    request.fullName,
                    request.email,
                    request.password,
                    request.department,
                    request.contactNumber,
                    actorName
            ));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @PostMapping("/events/{eventId}/assign-organizer")
    public ResponseEntity<?> assignOrganizer(
            @PathVariable Long eventId,
            @RequestBody AssignOrganizerRequest request,
            @RequestHeader(value = "X-Actor-Name", required = false) String actorName
    ) {
        try {
            return ResponseEntity.ok(adminService.assignOrganizerToEvent(eventId, request.organizerId, actorName));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @GetMapping("/students")
    public List<Map<String, Object>> getStudents() {
        return adminService.getStudents();
    }

    @PatchMapping("/users/{userId}/status")
    public ResponseEntity<?> toggleUserStatus(
            @PathVariable Long userId,
            @RequestBody StatusUpdateRequest request,
            @RequestHeader(value = "X-Actor-Name", required = false) String actorName
    ) {
        try {
            return ResponseEntity.ok(adminService.toggleUserStatus(userId, Boolean.TRUE.equals(request.active), actorName));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @DeleteMapping("/users/{userId}")
    public ResponseEntity<?> deleteUser(
            @PathVariable Long userId,
            @RequestHeader(value = "X-Actor-Name", required = false) String actorName
    ) {
        try {
            return ResponseEntity.ok(adminService.deleteUser(userId, actorName));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @GetMapping("/events")
    public List<Map<String, Object>> getEvents() {
        return adminService.getEventsWithAssignment();
    }

    @PostMapping("/events")
    public ResponseEntity<?> createEvent(
            @RequestBody Event event,
            @RequestHeader(value = "X-Actor-Name", required = false) String actorName,
            @RequestHeader(value = "X-Actor-Email", required = false) String actorEmail
    ) {
        try {
            Event saved = eventService.saveEvent(event);
            auditLogService.log(
                    null,
                    actorName != null ? actorName : "Platform Admin",
                    actorEmail,
                    "ADMIN",
                    "EVENT_CREATED",
                    "EVENT",
                    saved.getId(),
                    saved.getEventName(),
                    "Created event in category " + saved.getCategory() + " at " + saved.getVenue()
            );
            return ResponseEntity.ok(saved);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @DeleteMapping("/events/{eventId}")
    public ResponseEntity<?> deleteEvent(
            @PathVariable Long eventId,
            @RequestHeader(value = "X-Actor-Name", required = false) String actorName,
            @RequestHeader(value = "X-Actor-Email", required = false) String actorEmail
    ) {
        try {
            Event existing = eventService.getEventById(eventId)
                    .orElseThrow(() -> new RuntimeException("Event not found."));
            String name = existing.getEventName();
            eventService.deleteEvent(eventId);
            auditLogService.log(
                    null,
                    actorName != null ? actorName : "Platform Admin",
                    actorEmail,
                    "ADMIN",
                    "EVENT_DELETED",
                    "EVENT",
                    eventId,
                    name,
                    "Deleted event \"" + name + "\""
            );
            return ResponseEntity.ok(Map.of("message", "Event deleted successfully!"));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @GetMapping("/registrations")
    public List<Map<String, Object>> getAllRegistrations() {
        return adminService.getAllRegistrations();
    }

    @GetMapping("/audit-logs")
    public List<AuditLog> getAuditLogs(@RequestParam(required = false, defaultValue = "ALL") String role) {
        return adminService.getAuditLogs(role);
    }

    @GetMapping("/admins")
    public List<Admin> getAdmins() {
        return adminService.getAdmins();
    }

    @PostMapping("/admins")
    public ResponseEntity<?> createAdmin(
            @RequestBody CreateAdminRequest request,
            @RequestHeader(value = "X-Actor-Name", required = false) String actorName
    ) {
        try {
            return ResponseEntity.ok(adminService.createAdmin(
                    request.fullName,
                    request.email,
                    request.password,
                    actorName
            ));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    public static class CreateUserRequest {
        public String fullName;
        public String email;
        public String password;
        public String department;
        public String contactNumber;
    }

    public static class AssignOrganizerRequest {
        public Long organizerId;
    }

    public static class StatusUpdateRequest {
        public Boolean active;
    }

    public static class CreateAdminRequest {
        public String fullName;
        public String email;
        public String password;
    }
}
