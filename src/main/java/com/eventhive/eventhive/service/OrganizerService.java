package com.eventhive.eventhive.service;

import com.eventhive.eventhive.entity.*;
import com.eventhive.eventhive.repository.*;

import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;

@Service
public class OrganizerService {

    private static final Set<String> ALLOWED_PARTICIPATION_TYPES = Set.of("SOLO", "GROUP", "BOTH");
    private static final Set<String> ALLOWED_MODES = Set.of("SOLO", "GROUP");

    private final UserRepository userRepository;
    private final EventRepository eventRepository;
    private final EventOrganizerRepository eventOrganizerRepository;
    private final ActivityRepository activityRepository;
    private final ActivityRegistrationRepository activityRegistrationRepository;
    private final EventRegistrationRepository eventRegistrationRepository;
    private final EventService eventService;
    private final AuditLogService auditLogService;

    public OrganizerService(UserRepository userRepository,
                            EventRepository eventRepository,
                            EventOrganizerRepository eventOrganizerRepository,
                            ActivityRepository activityRepository,
                            ActivityRegistrationRepository activityRegistrationRepository,
                            EventRegistrationRepository eventRegistrationRepository,
                            EventService eventService,
                            AuditLogService auditLogService) {
        this.userRepository = userRepository;
        this.eventRepository = eventRepository;
        this.eventOrganizerRepository = eventOrganizerRepository;
        this.activityRepository = activityRepository;
        this.activityRegistrationRepository = activityRegistrationRepository;
        this.eventRegistrationRepository = eventRegistrationRepository;
        this.eventService = eventService;
        this.auditLogService = auditLogService;
    }

    public Map<String, Object> getDashboard(Long organizerId) {
        User organizer = requireOrganizer(organizerId);

        List<EventOrganizer> assignments = eventOrganizerRepository.findByOrganizerId(organizerId);
        List<Long> eventIds = assignments.stream()
                .map(a -> a.getEvent().getId())
                .distinct()
                .toList();

        List<Event> assignedEvents = eventIds.stream()
                .map(eventService::getEventById)
                .flatMap(Optional::stream)
                .toList();

        List<Map<String, Object>> performances = new ArrayList<>();
        for (Long eventId : eventIds) {
            activityRepository.findByEventIdAndDeletedFalseOrderByIdDesc(eventId)
                    .forEach(act -> performances.add(toActivityMap(act)));
        }

        List<ActivityRegistration> rawRequests = eventIds.isEmpty()
                ? List.of()
                : activityRegistrationRepository.findByActivityEventIdInOrderByRegisteredAtDesc(eventIds);

        List<Map<String, Object>> participationRequests = rawRequests.stream()
                .map(this::toRequestMap)
                .toList();

        List<EventRegistration> rawEventRegs = eventIds.isEmpty()
                ? List.of()
                : eventRegistrationRepository.findByEventIdInOrderByRegisteredAtDesc(eventIds);

        List<Map<String, Object>> eventRegistrations = rawEventRegs.stream()
                .map(this::toEventRegMap)
                .toList();

        long pendingRequests = rawRequests.stream().filter(r -> "PENDING".equalsIgnoreCase(r.getStatus())).count();
        long approvedRequests = rawRequests.stream().filter(r -> "APPROVED".equalsIgnoreCase(r.getStatus())).count();

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("assignedEventsCount", assignedEvents.size());
        stats.put("performancesCount", performances.size());
        stats.put("pendingRequestsCount", pendingRequests);
        stats.put("approvedRequestsCount", approvedRequests);
        stats.put("eventParticipantsCount",
                rawEventRegs.stream().filter(r -> "CONFIRMED".equalsIgnoreCase(r.getStatus())).count());

        Map<String, Object> organizerInfo = new LinkedHashMap<>();
        organizerInfo.put("id", organizer.getId());
        organizerInfo.put("fullName", organizer.getFullName());
        organizerInfo.put("email", organizer.getEmail());
        organizerInfo.put("department", organizer.getDepartment() != null ? organizer.getDepartment() : "");

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("organizer", organizerInfo);
        result.put("stats", stats);
        result.put("assignedEvents", assignedEvents);
        result.put("performances", performances);
        result.put("participationRequests", participationRequests);
        result.put("eventRegistrations", eventRegistrations);
        return result;
    }

    public Map<String, Object> createPerformance(Long organizerId,
                                                 Long eventId,
                                                 String name,
                                                 String description,
                                                 String participationType,
                                                 Integer maxCapacity,
                                                 Integer minTeamSize,
                                                 Integer maxTeamSize,
                                                 LocalDateTime registrationDeadline,
                                                 String eligibilityCriteria) {
        User organizer = requireOrganizer(organizerId);
        Event event = requireAssignedEvent(organizerId, eventId);

        if (name == null || name.isBlank()) {
            throw new RuntimeException("Performance title is required.");
        }
        if (description == null || description.isBlank()) {
            throw new RuntimeException("Performance description is required.");
        }

        String pType = (participationType == null || participationType.isBlank())
                ? "SOLO"
                : participationType.trim().toUpperCase();
        if (!ALLOWED_PARTICIPATION_TYPES.contains(pType)) {
            throw new RuntimeException("Participation type must be SOLO, GROUP, or BOTH.");
        }

        int cap = (maxCapacity != null && maxCapacity > 0) ? maxCapacity : 25;
        int minTeam = (minTeamSize != null && minTeamSize > 0) ? minTeamSize : 1;
        int maxTeam = (maxTeamSize != null && maxTeamSize >= minTeam)
                ? maxTeamSize
                : ("SOLO".equals(pType) ? 1 : Math.max(minTeam, 5));

        LocalDateTime deadline = registrationDeadline != null
                ? registrationDeadline
                : (event.getRegistrationDeadline() != null
                    ? event.getRegistrationDeadline()
                    : LocalDateTime.now().plusDays(14));

        Activity activity = new Activity();
        activity.setEvent(event);
        activity.setName(name.trim());
        activity.setDescription(description.trim());
        activity.setParticipationType(pType);
        activity.setMaxCapacity(cap);
        activity.setMinTeamSize(minTeam);
        activity.setMaxTeamSize(maxTeam);
        activity.setRegistrationDeadline(deadline);
        activity.setEligibilityCriteria(blankToNull(eligibilityCriteria));
        activity.setStatus("OPEN");
        activity.setDeleted(false);

        Activity saved = activityRepository.save(activity);

        auditLogService.log(
                organizer.getId(),
                organizer.getFullName(),
                organizer.getEmail(),
                "ORGANIZER",
                "PERFORMANCE_CREATED",
                "PERFORMANCE",
                saved.getId(),
                saved.getName(),
                "Created " + pType + " performance \"" + saved.getName() + "\" under \"" + event.getEventName() + "\""
        );

        Map<String, Object> response = toActivityMap(saved);
        response.put("message", "Performance \"" + saved.getName() + "\" created!");
        return response;
    }

    public Map<String, Object> updatePerformanceStatus(Long organizerId, Long activityId, String status) {
        User organizer = requireOrganizer(organizerId);
        Activity activity = activityRepository.findById(activityId)
                .filter(a -> !Boolean.TRUE.equals(a.getDeleted()))
                .orElseThrow(() -> new RuntimeException("Performance not found."));

        requireAssignedEvent(organizerId, activity.getEvent().getId());

        String normalized = status != null ? status.trim().toUpperCase() : "";
        if (!"OPEN".equals(normalized) && !"CLOSED".equals(normalized)) {
            throw new RuntimeException("Status must be OPEN or CLOSED.");
        }

        activity.setStatus(normalized);
        Activity saved = activityRepository.save(activity);

        auditLogService.log(
                organizer.getId(),
                organizer.getFullName(),
                organizer.getEmail(),
                "ORGANIZER",
                "PERFORMANCE_UPDATED",
                "PERFORMANCE",
                saved.getId(),
                saved.getName(),
                "Changed performance status to " + normalized + " (" + saved.getEvent().getEventName() + ")"
        );

        Map<String, Object> res = toActivityMap(saved);
        res.put("message", "Performance marked as " + normalized + ".");
        return res;
    }

    public Map<String, Object> deletePerformance(Long organizerId, Long activityId) {
        User organizer = requireOrganizer(organizerId);
        Activity activity = activityRepository.findById(activityId)
                .filter(a -> !Boolean.TRUE.equals(a.getDeleted()))
                .orElseThrow(() -> new RuntimeException("Performance not found."));

        requireAssignedEvent(organizerId, activity.getEvent().getId());

        activity.setDeleted(true);
        activity.setStatus("CLOSED");
        activityRepository.save(activity);

        auditLogService.log(
                organizer.getId(),
                organizer.getFullName(),
                organizer.getEmail(),
                "ORGANIZER",
                "PERFORMANCE_DELETED",
                "PERFORMANCE",
                activity.getId(),
                activity.getName(),
                "Deleted performance \"" + activity.getName() + "\" from \"" + activity.getEvent().getEventName() + "\""
        );

        return Map.of("message", "Performance \"" + activity.getName() + "\" removed.");
    }

    public Map<String, Object> decideParticipationRequest(Long organizerId, Long requestId, String decision) {
        User organizer = requireOrganizer(organizerId);
        ActivityRegistration req = activityRegistrationRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("Participation request not found."));

        requireAssignedEvent(organizerId, req.getActivity().getEvent().getId());

        String normalized = decision != null ? decision.trim().toUpperCase() : "";
        if (!"APPROVED".equals(normalized) && !"REJECTED".equals(normalized)) {
            throw new RuntimeException("Decision must be APPROVED or REJECTED.");
        }

        if ("APPROVED".equals(normalized) && !"APPROVED".equalsIgnoreCase(req.getStatus())) {
            long approvedCount = activityRegistrationRepository.countByActivityIdAndStatus(
                    req.getActivity().getId(), "APPROVED");
            if (approvedCount >= req.getActivity().getMaxCapacity()) {
                throw new RuntimeException("This performance has reached maximum participant capacity.");
            }
        }

        req.setStatus(normalized);
        req.setReviewedBy(organizer);
        req.setReviewedAt(LocalDateTime.now());
        ActivityRegistration saved = activityRegistrationRepository.save(req);

        String actionName = "APPROVED".equals(normalized) ? "PARTICIPATION_ALLOWED" : "PARTICIPATION_REJECTED";
        auditLogService.log(
                organizer.getId(),
                organizer.getFullName(),
                organizer.getEmail(),
                "ORGANIZER",
                actionName,
                "PARTICIPATION_REQUEST",
                saved.getId(),
                saved.getActivity().getName(),
                ("APPROVED".equals(normalized) ? "Allowed " : "Rejected ")
                        + saved.getStudent().getFullName()
                        + " for \"" + saved.getActivity().getName()
                        + "\" (" + saved.getActivity().getEvent().getEventName() + ")"
        );

        Map<String, Object> res = toRequestMap(saved);
        res.put("message", ("APPROVED".equals(normalized) ? "Allowed " : "Rejected ")
                + saved.getStudent().getFullName() + "'s request!");
        return res;
    }

    public Map<String, Object> deleteParticipationRequest(Long organizerId, Long requestId) {
        User organizer = requireOrganizer(organizerId);
        ActivityRegistration req = activityRegistrationRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("Participation request not found."));

        requireAssignedEvent(organizerId, req.getActivity().getEvent().getId());

        String studentName = req.getStudent().getFullName();
        String perfName = req.getActivity().getName();
        String eventName = req.getActivity().getEvent().getEventName();

        activityRegistrationRepository.delete(req);

        auditLogService.log(
                organizer.getId(),
                organizer.getFullName(),
                organizer.getEmail(),
                "ORGANIZER",
                "PARTICIPATION_DELETED",
                "PARTICIPATION_REQUEST",
                requestId,
                perfName,
                "Deleted participation request from " + studentName + " for \"" + perfName + "\" (" + eventName + ")"
        );

        return Map.of("message", "Deleted " + studentName + "'s request for " + perfName + ".");
    }

    public Map<String, Object> deleteEventRegistration(Long organizerId, Long regId) {
        User organizer = requireOrganizer(organizerId);
        EventRegistration reg = eventRegistrationRepository.findById(regId)
                .orElseThrow(() -> new RuntimeException("Event registration not found."));

        requireAssignedEvent(organizerId, reg.getEvent().getId());

        String studentName = reg.getStudent().getFullName();
        String eventName = reg.getEvent().getEventName();
        String regType = reg.getRegistrationType();

        eventRegistrationRepository.delete(reg);

        auditLogService.log(
                organizer.getId(),
                organizer.getFullName(),
                organizer.getEmail(),
                "ORGANIZER",
                "EVENT_PARTICIPANT_REMOVED",
                "EVENT",
                reg.getEvent().getId(),
                eventName,
                "Removed " + regType + " registration for " + studentName + " from \"" + eventName + "\""
        );

        return Map.of("message", "Removed " + studentName + "'s event registration.");
    }

    // Student performance endpoints
    public List<Map<String, Object>> getPerformancesForEvent(Long eventId) {
        return activityRepository.findByEventIdAndDeletedFalseOrderByIdDesc(eventId)
                .stream()
                .map(this::toActivityMap)
                .toList();
    }

    public List<Map<String, Object>> getStudentPerformanceRequests(Long studentId) {
        return activityRegistrationRepository.findByStudentIdOrderByRegisteredAtDesc(studentId)
                .stream()
                .filter(r -> !Boolean.TRUE.equals(r.getActivity().getDeleted()))
                .map(this::toRequestMap)
                .toList();
    }

    public Map<String, Object> submitPerformanceRequest(Long activityId,
                                                        Long studentId,
                                                        String participationMode,
                                                        String notes) {
        if (activityId == null || studentId == null) {
            throw new RuntimeException("Performance ID and Student ID are required.");
        }

        Activity activity = activityRepository.findById(activityId)
                .filter(a -> !Boolean.TRUE.equals(a.getDeleted()))
                .orElseThrow(() -> new RuntimeException("Performance not found."));

        User student = userRepository.findById(studentId)
                .orElseThrow(() -> new RuntimeException("Student not found."));

        if (!"STUDENT".equalsIgnoreCase(student.getRole())) {
            throw new RuntimeException("Only students can submit participation requests.");
        }

        if (!"OPEN".equalsIgnoreCase(activity.getStatus())) {
            throw new RuntimeException("Participation requests for this performance are closed.");
        }

        String mode = (participationMode == null || participationMode.isBlank())
                ? ("GROUP".equalsIgnoreCase(activity.getParticipationType()) ? "GROUP" : "SOLO")
                : participationMode.trim().toUpperCase();

        if (!ALLOWED_MODES.contains(mode)) {
            throw new RuntimeException("Participation mode must be SOLO or GROUP.");
        }

        if (!"BOTH".equalsIgnoreCase(activity.getParticipationType())
                && !activity.getParticipationType().equalsIgnoreCase(mode)) {
            throw new RuntimeException("This performance only accepts " + activity.getParticipationType() + " entries.");
        }

        Optional<ActivityRegistration> existingOpt =
                activityRegistrationRepository.findByActivityIdAndStudentId(activityId, studentId);

        ActivityRegistration reg;
        if (existingOpt.isPresent()) {
            reg = existingOpt.get();
            if ("PENDING".equalsIgnoreCase(reg.getStatus()) || "APPROVED".equalsIgnoreCase(reg.getStatus())) {
                throw new RuntimeException("You already have a " + reg.getStatus().toLowerCase() + " request for this performance.");
            }
            reg.setParticipationMode(mode);
            reg.setNotes(blankToNull(notes));
            reg.setStatus("PENDING");
            reg.setReviewedBy(null);
            reg.setReviewedAt(null);
            reg.setRegisteredAt(LocalDateTime.now());
        } else {
            reg = new ActivityRegistration();
            reg.setActivity(activity);
            reg.setStudent(student);
            reg.setParticipationMode(mode);
            reg.setNotes(blankToNull(notes));
            reg.setStatus("PENDING");
            reg.setRegisteredAt(LocalDateTime.now());
        }

        ActivityRegistration saved = activityRegistrationRepository.save(reg);

        auditLogService.log(
                student.getId(),
                student.getFullName(),
                student.getEmail(),
                "STUDENT",
                "PERFORMANCE_REQUESTED",
                "PERFORMANCE",
                activity.getId(),
                activity.getName(),
                "Requested " + mode + " participation in \"" + activity.getName() + "\" (" + activity.getEvent().getEventName() + ")"
        );

        Map<String, Object> res = toRequestMap(saved);
        res.put("message", "Participation request sent for \"" + activity.getName() + "\"! Waiting for organizer approval.");
        return res;
    }

    public Map<String, Object> cancelStudentPerformanceRequest(Long requestId, Long studentId) {
        ActivityRegistration req = activityRegistrationRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("Request not found."));
        if (studentId != null && !req.getStudent().getId().equals(studentId)) {
            throw new RuntimeException("You can only cancel your own request.");
        }
        req.setStatus("CANCELLED");
        ActivityRegistration saved = activityRegistrationRepository.save(req);
        Map<String, Object> res = toRequestMap(saved);
        res.put("message", "Cancelled participation request for " + saved.getActivity().getName() + ".");
        return res;
    }

    private User requireOrganizer(Long organizerId) {
        User user = userRepository.findById(organizerId)
                .orElseThrow(() -> new RuntimeException("Organizer account not found."));
        if (!"ORGANIZER".equalsIgnoreCase(user.getRole())) {
            throw new RuntimeException("Account does not have ORGANIZER permissions.");
        }
        if (Boolean.FALSE.equals(user.getActive())) {
            throw new RuntimeException("Organizer account is deactivated.");
        }
        return user;
    }

    private Event requireAssignedEvent(Long organizerId, Long eventId) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new RuntimeException("Event not found."));
        EventOrganizer assignment = eventOrganizerRepository.findByEventId(eventId)
                .orElseThrow(() -> new RuntimeException("You are not assigned to manage this event."));
        if (!assignment.getOrganizer().getId().equals(organizerId)) {
            throw new RuntimeException("You are not assigned to manage \"" + event.getEventName() + "\".");
        }
        return event;
    }

    private Map<String, Object> toActivityMap(Activity act) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", act.getId());
        map.put("eventId", act.getEvent().getId());
        map.put("eventName", act.getEvent().getEventName());
        map.put("name", act.getName());
        map.put("description", act.getDescription());
        map.put("participationType", act.getParticipationType());
        map.put("maxCapacity", act.getMaxCapacity());
        map.put("minTeamSize", act.getMinTeamSize());
        map.put("maxTeamSize", act.getMaxTeamSize());
        map.put("registrationDeadline", act.getRegistrationDeadline());
        map.put("eligibilityCriteria", act.getEligibilityCriteria() != null ? act.getEligibilityCriteria() : "");
        map.put("status", act.getStatus());
        map.put("approvedCount", activityRegistrationRepository.countByActivityIdAndStatus(act.getId(), "APPROVED"));
        map.put("pendingCount", activityRegistrationRepository.countByActivityIdAndStatus(act.getId(), "PENDING"));
        return map;
    }

    private Map<String, Object> toRequestMap(ActivityRegistration reg) {
        Activity act = reg.getActivity();
        User student = reg.getStudent();
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", reg.getId());
        map.put("activityId", act.getId());
        map.put("activityName", act.getName());
        map.put("eventId", act.getEvent().getId());
        map.put("eventName", act.getEvent().getEventName());
        map.put("studentId", student.getId());
        map.put("studentName", student.getFullName());
        map.put("studentEmail", student.getEmail());
        map.put("rollNumber", student.getRollNumber() != null ? student.getRollNumber() : "");
        map.put("department", student.getDepartment() != null ? student.getDepartment() : "");
        map.put("participationMode", reg.getParticipationMode());
        map.put("status", reg.getStatus());
        map.put("notes", reg.getNotes() != null ? reg.getNotes() : "");
        map.put("registeredAt", reg.getRegisteredAt());
        map.put("reviewedAt", reg.getReviewedAt());
        return map;
    }

    private Map<String, Object> toEventRegMap(EventRegistration reg) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", reg.getId());
        map.put("eventId", reg.getEvent().getId());
        map.put("eventName", reg.getEvent().getEventName());
        map.put("studentId", reg.getStudent().getId());
        map.put("studentName", reg.getStudent().getFullName());
        map.put("studentEmail", reg.getStudent().getEmail());
        map.put("rollNumber", reg.getStudent().getRollNumber() != null ? reg.getStudent().getRollNumber() : "");
        map.put("registrationType", reg.getRegistrationType());
        map.put("status", reg.getStatus());
        map.put("registeredAt", reg.getRegisteredAt());
        return map;
    }

    private String blankToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
