package com.eventhive.eventhive.service;

import com.eventhive.eventhive.entity.Event;
import com.eventhive.eventhive.entity.EventRegistration;
import com.eventhive.eventhive.entity.User;
import com.eventhive.eventhive.repository.EventRegistrationRepository;
import com.eventhive.eventhive.repository.EventRepository;
import com.eventhive.eventhive.repository.UserRepository;

import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class RegistrationService {

    private static final Set<String> ALLOWED_TYPES = Set.of("AUDIENCE", "PARTICIPANT");

    private final EventRegistrationRepository registrationRepository;
    private final EventRepository eventRepository;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;

    public RegistrationService(EventRegistrationRepository registrationRepository,
                               EventRepository eventRepository,
                               UserRepository userRepository,
                               AuditLogService auditLogService) {
        this.registrationRepository = registrationRepository;
        this.eventRepository = eventRepository;
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
    }

    public List<Map<String, Object>> getStudentRegistrations(Long studentId) {
        if (!userRepository.existsById(studentId)) {
            throw new RuntimeException("Student account not found.");
        }
        return registrationRepository.findByStudentIdOrderByRegisteredAtDesc(studentId)
                .stream()
                .map(this::toResponseMap)
                .toList();
    }

    public Map<String, Object> registerForEvent(Long eventId, Long studentId, String registrationType) {
        if (eventId == null || studentId == null) {
            throw new RuntimeException("Event ID and Student ID are required.");
        }

        String normalizedType = normalizeType(registrationType);

        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new RuntimeException("Event not found."));

        User student = userRepository.findById(studentId)
                .orElseThrow(() -> new RuntimeException("Student account not found."));

        if (!"STUDENT".equalsIgnoreCase(student.getRole())) {
            throw new RuntimeException("Only student accounts can register for events.");
        }

        if (!event.isRegistrationOpen()) {
            throw new RuntimeException("Registration for this event is closed.");
        }

        EventRegistration existing = registrationRepository
                .findByEventIdAndStudentId(eventId, studentId)
                .orElse(null);

        if (existing != null) {
            if ("CONFIRMED".equalsIgnoreCase(existing.getStatus())) {
                existing.setRegistrationType(normalizedType);
                EventRegistration updated = registrationRepository.save(existing);
                return toResponseMap(updated, "Registration updated to " + normalizedType + "!");
            }

            // Re-activate cancelled registration after capacity check
            ensureCapacityAvailable(event);
            existing.setRegistrationType(normalizedType);
            existing.setStatus("CONFIRMED");
            existing.setCancelledAt(null);
            existing.setRegisteredAt(LocalDateTime.now());
            return toResponseMap(registrationRepository.save(existing),
                    "Registered as " + normalizedType + "!");
        }

        ensureCapacityAvailable(event);

        EventRegistration registration = new EventRegistration();
        registration.setEvent(event);
        registration.setStudent(student);
        registration.setRegistrationType(normalizedType);
        registration.setStatus("CONFIRMED");
        registration.setRegisteredAt(LocalDateTime.now());

        EventRegistration saved = registrationRepository.save(registration);
        auditLogService.log(
                student.getId(),
                student.getFullName(),
                student.getEmail(),
                "STUDENT",
                "STUDENT_REGISTERED",
                "EVENT",
                event.getId(),
                event.getEventName(),
                "Registered as " + normalizedType
        );
        return toResponseMap(saved,
                "Successfully registered as " + normalizedType + "!");
    }

    public Map<String, Object> updateRegistrationType(Long registrationId, Long studentId, String registrationType) {
        String normalizedType = normalizeType(registrationType);
        EventRegistration registration = registrationRepository.findById(registrationId)
                .orElseThrow(() -> new RuntimeException("Registration not found."));

        if (studentId != null && !registration.getStudent().getId().equals(studentId)) {
            throw new RuntimeException("You can only update your own registration.");
        }

        if (!"CONFIRMED".equalsIgnoreCase(registration.getStatus())) {
            throw new RuntimeException("Cannot update a cancelled registration.");
        }

        if (!registration.getEvent().isRegistrationOpen()) {
            throw new RuntimeException("Registration deadline has passed.");
        }

        registration.setRegistrationType(normalizedType);
        return toResponseMap(registrationRepository.save(registration),
                "Updated registration type to " + normalizedType + ".");
    }

    public Map<String, Object> cancelRegistration(Long registrationId, Long studentId) {
        EventRegistration registration = registrationRepository.findById(registrationId)
                .orElseThrow(() -> new RuntimeException("Registration not found."));

        if (studentId != null && !registration.getStudent().getId().equals(studentId)) {
            throw new RuntimeException("You can only cancel your own registration.");
        }

        registration.setStatus("CANCELLED");
        registration.setCancelledAt(LocalDateTime.now());
        EventRegistration saved = registrationRepository.save(registration);
        auditLogService.log(
                saved.getStudent().getId(),
                saved.getStudent().getFullName(),
                saved.getStudent().getEmail(),
                "STUDENT",
                "REGISTRATION_CANCELLED",
                "EVENT",
                saved.getEvent().getId(),
                saved.getEvent().getEventName(),
                "Cancelled " + saved.getRegistrationType() + " registration"
        );
        return toResponseMap(saved,
                "Registration cancelled.");
    }

    private void ensureCapacityAvailable(Event event) {
        long confirmedCount = registrationRepository.countByEventIdAndStatus(event.getId(), "CONFIRMED");
        if (event.getMaxCapacity() != null && confirmedCount >= event.getMaxCapacity()) {
            throw new RuntimeException("This event has reached maximum capacity.");
        }
    }

    private String normalizeType(String registrationType) {
        if (registrationType == null) {
            throw new RuntimeException("Please select AUDIENCE or PARTICIPANT.");
        }
        String upper = registrationType.trim().toUpperCase();
        if (!ALLOWED_TYPES.contains(upper)) {
            throw new RuntimeException("Registration type must be AUDIENCE or PARTICIPANT.");
        }
        return upper;
    }

    private Map<String, Object> toResponseMap(EventRegistration reg) {
        return toResponseMap(reg, null);
    }

    private Map<String, Object> toResponseMap(EventRegistration reg, String message) {
        Event event = reg.getEvent();
        Map<String, Object> map = new LinkedHashMap<>();
        if (message != null) {
            map.put("message", message);
        }
        map.put("id", reg.getId());
        map.put("eventId", event.getId());
        map.put("studentId", reg.getStudent().getId());
        map.put("eventName", event.getEventName());
        map.put("category", event.getCategory());
        map.put("venue", event.getVenue());
        map.put("imageUrl", event.getImageUrl());
        map.put("startDateTime", event.getStartDateTime());
        map.put("endDateTime", event.getEndDateTime());
        map.put("eventStatus", event.getStatus());
        map.put("registrationOpen", event.isRegistrationOpen());
        map.put("registrationType", reg.getRegistrationType());
        map.put("status", reg.getStatus());
        map.put("registeredAt", reg.getRegisteredAt());
        map.put("cancelledAt", reg.getCancelledAt());
        return map;
    }
}
