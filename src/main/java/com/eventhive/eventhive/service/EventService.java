package com.eventhive.eventhive.service;

import com.eventhive.eventhive.entity.Event;
import com.eventhive.eventhive.entity.EventCategory;
import com.eventhive.eventhive.repository.EventCategoryRepository;
import com.eventhive.eventhive.repository.EventRegistrationRepository;
import com.eventhive.eventhive.repository.EventRepository;

import org.springframework.stereotype.Service;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class EventService {

    private final EventRepository eventRepository;
    private final EventCategoryRepository eventCategoryRepository;
    private final EventRegistrationRepository registrationRepository;

    public EventService(EventRepository eventRepository,
                        EventCategoryRepository eventCategoryRepository,
                        EventRegistrationRepository registrationRepository) {
        this.eventRepository = eventRepository;
        this.eventCategoryRepository = eventCategoryRepository;
        this.registrationRepository = registrationRepository;
    }

    private Event enrichCounts(Event event) {
        if (event == null || event.getId() == null) {
            return event;
        }
        Long id = event.getId();
        event.setConfirmedCount(registrationRepository.countByEventIdAndStatus(id, "CONFIRMED"));
        event.setParticipantCount(
                registrationRepository.countByEventIdAndRegistrationTypeAndStatus(id, "PARTICIPANT", "CONFIRMED")
        );
        event.setAudienceCount(
                registrationRepository.countByEventIdAndRegistrationTypeAndStatus(id, "AUDIENCE", "CONFIRMED")
        );
        return event;
    }

    // Get all events
    public List<Event> getAllEvents() {
        List<Event> events = eventRepository.findAll();
        events.forEach(this::enrichCounts);
        return events;
    }

    // Search/filter events by keyword, category, status, and date range
    public List<Event> searchEvents(String query,
                                    String category,
                                    String status,
                                    LocalDate dateFrom,
                                    LocalDate dateTo) {
        String normalizedQuery = query != null ? query.trim().toLowerCase() : "";
        String normalizedCategory = category != null ? category.trim().toLowerCase() : "";
        String normalizedStatus = status != null ? status.trim().toLowerCase() : "";

        return getAllEvents().stream()
                .filter(event -> {
                    if (!normalizedQuery.isEmpty()) {
                        String haystack = String.join(" ",
                                safe(event.getEventName()),
                                safe(event.getDescription()),
                                safe(event.getCategory()),
                                safe(event.getVenue()),
                                safe(event.getOrganizerName())
                        ).toLowerCase();
                        if (!haystack.contains(normalizedQuery)) {
                            return false;
                        }
                    }

                    if (!normalizedCategory.isEmpty() && !"all".equals(normalizedCategory)) {
                        if (!safe(event.getCategory()).equalsIgnoreCase(normalizedCategory)) {
                            return false;
                        }
                    }

                    if (!normalizedStatus.isEmpty() && !"all".equals(normalizedStatus)) {
                        if (!safe(event.getStatus()).equalsIgnoreCase(normalizedStatus)) {
                            return false;
                        }
                    }

                    LocalDate eventDate = event.getEventDate();
                    if (dateFrom != null && (eventDate == null || eventDate.isBefore(dateFrom))) {
                        return false;
                    }
                    if (dateTo != null && (eventDate == null || eventDate.isAfter(dateTo))) {
                        return false;
                    }

                    return true;
                })
                .toList();
    }

    public List<EventCategory> getAllCategories() {
        return eventCategoryRepository.findAllByOrderByDisplayOrderAsc();
    }

    // Get event by ID
    public Optional<Event> getEventById(Long id) {
        return eventRepository.findById(id).map(this::enrichCounts);
    }

    // Add or update an event
    public Event saveEvent(Event event) {
        if ((event.getName() == null || event.getName().isBlank()) && event.getEventName() != null) {
            event.setName(event.getEventName());
        }
        if (event.getCategoryId() == null) {
            event.setCategoryId(1L);
        }
        if (event.getImageUrl() == null || event.getImageUrl().isBlank()) {
            event.setImageUrl("/assets/images/events/farewell-banner.svg");
        }
        LocalDateTime start = event.getStartDateTime() != null ? event.getStartDateTime() : LocalDateTime.now().plusDays(7);
        LocalDateTime end = event.getEndDateTime() != null ? event.getEndDateTime() : start.plusHours(3);
        event.setStartDateTime(start);
        event.setEndDateTime(end);
        if (event.getRegistrationStart() == null) {
            event.setRegistrationStart(LocalDateTime.now());
        }
        if (event.getRegistrationDeadline() == null) {
            event.setRegistrationDeadline(start);
        }
        if (event.getMaxCapacity() == null || event.getMaxCapacity() <= 0) {
            event.setMaxCapacity(100);
        }
        return enrichCounts(eventRepository.save(event));
    }

    // Delete event
    public void deleteEvent(Long id) {
        eventRepository.deleteById(id);
    }

    private String safe(String value) {
        return value != null ? value : "";
    }
}
