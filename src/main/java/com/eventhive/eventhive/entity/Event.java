package com.eventhive.eventhive.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Entity
@Table(name = "events")
public class Event {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "event_name")
    private String eventName;

    @Column(length = 1000)
    private String description;

    @Column(name = "category_id", nullable = false)
    private Long categoryId;

    private String category;

    @Column(name = "image_url", nullable = false)
    private String imageUrl;

    @Column(name = "event_date", nullable = false)
    private LocalDate eventDate;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    private String venue;

    @Column(name = "registration_start", nullable = false)
    private LocalDateTime registrationStart;

    @Column(name = "registration_deadline", nullable = false)
    private LocalDateTime registrationDeadline;

    @Column(name = "max_capacity", nullable = false)
    private Integer maxCapacity;

    @Column(name = "start_date_time")
    private LocalDateTime startDateTime;

    @Column(name = "end_date_time")
    private LocalDateTime endDateTime;

    @Column(name = "organizer_name")
    private String organizerName;

    @Transient
    private Long confirmedCount;

    @Transient
    private Long participantCount;

    @Transient
    private Long audienceCount;

    // Default constructor required by JPA
    public Event() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
        if (this.eventName == null || this.eventName.isBlank()) {
            this.eventName = name;
        }
    }

    public String getEventName() {
        if (eventName != null && !eventName.isBlank()) {
            return eventName;
        }
        return name;
    }

    public void setEventName(String eventName) {
        this.eventName = eventName;
        if (eventName != null && !eventName.isBlank()) {
            this.name = eventName;
        }
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Long getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(Long categoryId) {
        this.categoryId = categoryId;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }

    public LocalDate getEventDate() {
        if (eventDate != null) {
            return eventDate;
        }
        return startDateTime != null ? startDateTime.toLocalDate() : null;
    }

    public void setEventDate(LocalDate eventDate) {
        this.eventDate = eventDate;
    }

    public LocalTime getStartTime() {
        if (startTime != null) {
            return startTime;
        }
        return startDateTime != null ? startDateTime.toLocalTime() : null;
    }

    public void setStartTime(LocalTime startTime) {
        this.startTime = startTime;
    }

    public LocalTime getEndTime() {
        if (endTime != null) {
            return endTime;
        }
        return endDateTime != null ? endDateTime.toLocalTime() : null;
    }

    public void setEndTime(LocalTime endTime) {
        this.endTime = endTime;
    }

    public String getVenue() {
        return venue;
    }

    public void setVenue(String venue) {
        this.venue = venue;
    }

    public LocalDateTime getRegistrationStart() {
        return registrationStart;
    }

    public void setRegistrationStart(LocalDateTime registrationStart) {
        this.registrationStart = registrationStart;
    }

    public LocalDateTime getRegistrationDeadline() {
        return registrationDeadline;
    }

    public void setRegistrationDeadline(LocalDateTime registrationDeadline) {
        this.registrationDeadline = registrationDeadline;
    }

    public Integer getMaxCapacity() {
        return maxCapacity;
    }

    public void setMaxCapacity(Integer maxCapacity) {
        this.maxCapacity = maxCapacity;
    }

    public LocalDateTime getStartDateTime() {
        if (startDateTime != null) {
            return startDateTime;
        }
        if (eventDate != null && startTime != null) {
            return LocalDateTime.of(eventDate, startTime);
        }
        return null;
    }

    public void setStartDateTime(LocalDateTime startDateTime) {
        this.startDateTime = startDateTime;
        if (startDateTime != null) {
            this.eventDate = startDateTime.toLocalDate();
            this.startTime = startDateTime.toLocalTime();
        }
    }

    public LocalDateTime getEndDateTime() {
        if (endDateTime != null) {
            return endDateTime;
        }
        if (eventDate != null && endTime != null) {
            return LocalDateTime.of(eventDate, endTime);
        }
        return null;
    }

    public void setEndDateTime(LocalDateTime endDateTime) {
        this.endDateTime = endDateTime;
        if (endDateTime != null) {
            this.endTime = endDateTime.toLocalTime();
        }
    }

    public String getOrganizerName() {
        return organizerName;
    }

    public void setOrganizerName(String organizerName) {
        this.organizerName = organizerName;
    }

    public Long getConfirmedCount() {
        return confirmedCount != null ? confirmedCount : 0L;
    }

    public void setConfirmedCount(Long confirmedCount) {
        this.confirmedCount = confirmedCount;
    }

    public Long getParticipantCount() {
        return participantCount != null ? participantCount : 0L;
    }

    public void setParticipantCount(Long participantCount) {
        this.participantCount = participantCount;
    }

    public Long getAudienceCount() {
        return audienceCount != null ? audienceCount : 0L;
    }

    public void setAudienceCount(Long audienceCount) {
        this.audienceCount = audienceCount;
    }

    @Transient
    public boolean isRegistrationOpen() {
        LocalDateTime now = LocalDateTime.now();
        if (registrationStart != null && now.isBefore(registrationStart)) {
            return false;
        }
        if (registrationDeadline != null && now.isAfter(registrationDeadline)) {
            return false;
        }
        return !"Completed".equalsIgnoreCase(getStatus());
    }

    // Automatically calculate event status
    @Transient
    public String getStatus() {
        LocalDateTime start = getStartDateTime();
        LocalDateTime end = getEndDateTime();

        if (start == null || end == null) {
            return "Upcoming";
        }

        LocalDateTime now = LocalDateTime.now();

        if (now.isBefore(start)) {
            return "Upcoming";
        } else if (now.isBefore(end)) {
            return "Ongoing";
        } else {
            return "Completed";
        }
    }
}
