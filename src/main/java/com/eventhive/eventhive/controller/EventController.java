package com.eventhive.eventhive.controller;

import com.eventhive.eventhive.entity.Event;
import com.eventhive.eventhive.entity.EventCategory;
import com.eventhive.eventhive.service.AuditLogService;
import com.eventhive.eventhive.service.EventService;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@RestController
@RequestMapping("/api/events")
@CrossOrigin(origins = "*")
public class EventController {

    private final EventService eventService;
    private final AuditLogService auditLogService;

    public EventController(EventService eventService, AuditLogService auditLogService) {
        this.eventService = eventService;
        this.auditLogService = auditLogService;
    }

    // Get all events
    @GetMapping
    public List<Event> getAllEvents() {
        return eventService.getAllEvents();
    }

    // Search/filter events
    @GetMapping("/search")
    public List<Event> searchEvents(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo
    ) {
        return eventService.searchEvents(q, category, status, dateFrom, dateTo);
    }

    // Get event categories
    @GetMapping("/categories")
    public List<EventCategory> getCategories() {
        return eventService.getAllCategories();
    }

    // Get event by ID
    @GetMapping("/{id}")
    public Event getEventById(@PathVariable Long id) {
        return eventService.getEventById(id)
                .orElseThrow(() ->
                    new RuntimeException("Event not found with ID: " + id));
    }

    // Add a new event
    @PostMapping
    public Event createEvent(
            @RequestBody Event event,
            @RequestHeader(value = "X-Actor-Id", required = false) Long actorId,
            @RequestHeader(value = "X-Actor-Name", required = false) String actorName,
            @RequestHeader(value = "X-Actor-Email", required = false) String actorEmail,
            @RequestHeader(value = "X-Actor-Role", required = false) String actorRole
    ) {
        Event saved = eventService.saveEvent(event);
        String resolvedName = actorName != null ? actorName : saved.getOrganizerName();
        String resolvedRole = actorRole != null ? actorRole : "ORGANIZER";
        auditLogService.log(
                actorId,
                resolvedName,
                actorEmail,
                resolvedRole,
                "EVENT_CREATED",
                "EVENT",
                saved.getId(),
                saved.getEventName(),
                "Created event \"" + saved.getEventName() + "\" (" + saved.getCategory() + ") at " + saved.getVenue()
        );
        return saved;
    }

    // Update an event
    @PutMapping("/{id}")
    public Event updateEvent(
            @PathVariable Long id,
            @RequestBody Event updatedEvent,
            @RequestHeader(value = "X-Actor-Id", required = false) Long actorId,
            @RequestHeader(value = "X-Actor-Name", required = false) String actorName,
            @RequestHeader(value = "X-Actor-Email", required = false) String actorEmail,
            @RequestHeader(value = "X-Actor-Role", required = false) String actorRole
    ) {
        Event existingEvent = eventService.getEventById(id)
                .orElseThrow(() ->
                    new RuntimeException("Event not found with ID: " + id));

        List<String> changedFields = collectChanges(existingEvent, updatedEvent);

        existingEvent.setEventName(updatedEvent.getEventName());
        existingEvent.setDescription(updatedEvent.getDescription());
        existingEvent.setCategory(updatedEvent.getCategory());
        existingEvent.setVenue(updatedEvent.getVenue());
        existingEvent.setStartDateTime(updatedEvent.getStartDateTime());
        existingEvent.setEndDateTime(updatedEvent.getEndDateTime());
        existingEvent.setOrganizerName(updatedEvent.getOrganizerName());
        if (updatedEvent.getMaxCapacity() != null && updatedEvent.getMaxCapacity() > 0) {
            existingEvent.setMaxCapacity(updatedEvent.getMaxCapacity());
        }
        if (updatedEvent.getCategoryId() != null) {
            existingEvent.setCategoryId(updatedEvent.getCategoryId());
        }
        if (updatedEvent.getImageUrl() != null && !updatedEvent.getImageUrl().isBlank()) {
            existingEvent.setImageUrl(updatedEvent.getImageUrl());
        }
        if (updatedEvent.getRegistrationDeadline() != null) {
            existingEvent.setRegistrationDeadline(updatedEvent.getRegistrationDeadline());
        }

        Event saved = eventService.saveEvent(existingEvent);
        String resolvedName = actorName != null ? actorName : saved.getOrganizerName();
        String resolvedRole = actorRole != null ? actorRole : "ORGANIZER";
        String summary = changedFields.isEmpty()
                ? "Updated event details"
                : "Updated: " + String.join(", ", changedFields);

        auditLogService.log(
                actorId,
                resolvedName,
                actorEmail,
                resolvedRole,
                "EVENT_UPDATED",
                "EVENT",
                saved.getId(),
                saved.getEventName(),
                summary
        );

        return saved;
    }

    // Delete an event
    @DeleteMapping("/{id}")
    public String deleteEvent(
            @PathVariable Long id,
            @RequestHeader(value = "X-Actor-Id", required = false) Long actorId,
            @RequestHeader(value = "X-Actor-Name", required = false) String actorName,
            @RequestHeader(value = "X-Actor-Email", required = false) String actorEmail,
            @RequestHeader(value = "X-Actor-Role", required = false) String actorRole
    ) {
        Event existing = eventService.getEventById(id).orElse(null);
        String eventName = existing != null ? existing.getEventName() : "Event #" + id;
        String resolvedName = actorName != null ? actorName : (existing != null ? existing.getOrganizerName() : "Organizer");
        String resolvedRole = actorRole != null ? actorRole : "ORGANIZER";

        eventService.deleteEvent(id);

        auditLogService.log(
                actorId,
                resolvedName,
                actorEmail,
                resolvedRole,
                "EVENT_DELETED",
                "EVENT",
                id,
                eventName,
                "Deleted event \"" + eventName + "\""
        );
        return "Event deleted successfully!";
    }

    private List<String> collectChanges(Event oldEv, Event newEv) {
        List<String> changes = new ArrayList<>();
        if (!Objects.equals(oldEv.getEventName(), newEv.getEventName())) {
            changes.add("name ('" + oldEv.getEventName() + "' -> '" + newEv.getEventName() + "')");
        }
        if (!Objects.equals(oldEv.getVenue(), newEv.getVenue())) {
            changes.add("venue ('" + oldEv.getVenue() + "' -> '" + newEv.getVenue() + "')");
        }
        if (!Objects.equals(oldEv.getCategory(), newEv.getCategory())) {
            changes.add("category ('" + oldEv.getCategory() + "' -> '" + newEv.getCategory() + "')");
        }
        if (!Objects.equals(oldEv.getStartDateTime(), newEv.getStartDateTime())) {
            changes.add("start time");
        }
        if (!Objects.equals(oldEv.getEndDateTime(), newEv.getEndDateTime())) {
            changes.add("end time");
        }
        if (newEv.getMaxCapacity() != null && !Objects.equals(oldEv.getMaxCapacity(), newEv.getMaxCapacity())) {
            changes.add("capacity (" + oldEv.getMaxCapacity() + " -> " + newEv.getMaxCapacity() + ")");
        }
        if (!Objects.equals(oldEv.getDescription(), newEv.getDescription())) {
            changes.add("description");
        }
        return changes;
    }
}
