package com.eventhive.eventhive.controller;

import com.eventhive.eventhive.service.OrganizerService;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Map;

@RestController
@RequestMapping("/api/organizer")
@CrossOrigin(origins = "*")
public class OrganizerController {

    private final OrganizerService organizerService;

    public OrganizerController(OrganizerService organizerService) {
        this.organizerService = organizerService;
    }

    @GetMapping("/{organizerId}/dashboard")
    public ResponseEntity<?> getDashboard(@PathVariable Long organizerId) {
        try {
            return ResponseEntity.ok(organizerService.getDashboard(organizerId));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @PostMapping("/{organizerId}/performances")
    public ResponseEntity<?> createPerformance(
            @PathVariable Long organizerId,
            @RequestBody CreatePerformanceRequest request
    ) {
        try {
            return ResponseEntity.ok(organizerService.createPerformance(
                    organizerId,
                    request.eventId,
                    request.name,
                    request.description,
                    request.participationType,
                    request.maxCapacity,
                    request.minTeamSize,
                    request.maxTeamSize,
                    request.registrationDeadline,
                    request.eligibilityCriteria
            ));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @PatchMapping("/{organizerId}/performances/{activityId}/status")
    public ResponseEntity<?> updatePerformanceStatus(
            @PathVariable Long organizerId,
            @PathVariable Long activityId,
            @RequestBody StatusRequest request
    ) {
        try {
            return ResponseEntity.ok(organizerService.updatePerformanceStatus(
                    organizerId, activityId, request.status));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @DeleteMapping("/{organizerId}/performances/{activityId}")
    public ResponseEntity<?> deletePerformance(
            @PathVariable Long organizerId,
            @PathVariable Long activityId
    ) {
        try {
            return ResponseEntity.ok(organizerService.deletePerformance(organizerId, activityId));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @PatchMapping("/{organizerId}/requests/{requestId}")
    public ResponseEntity<?> decideRequest(
            @PathVariable Long organizerId,
            @PathVariable Long requestId,
            @RequestBody DecisionRequest request
    ) {
        try {
            return ResponseEntity.ok(organizerService.decideParticipationRequest(
                    organizerId, requestId, request.decision));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @DeleteMapping("/{organizerId}/requests/{requestId}")
    public ResponseEntity<?> deleteRequest(
            @PathVariable Long organizerId,
            @PathVariable Long requestId
    ) {
        try {
            return ResponseEntity.ok(organizerService.deleteParticipationRequest(organizerId, requestId));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @DeleteMapping("/{organizerId}/event-registrations/{regId}")
    public ResponseEntity<?> deleteEventRegistration(
            @PathVariable Long organizerId,
            @PathVariable Long regId
    ) {
        try {
            return ResponseEntity.ok(organizerService.deleteEventRegistration(organizerId, regId));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    public static class CreatePerformanceRequest {
        public Long eventId;
        public String name;
        public String description;
        public String participationType;
        public Integer maxCapacity;
        public Integer minTeamSize;
        public Integer maxTeamSize;
        public LocalDateTime registrationDeadline;
        public String eligibilityCriteria;
    }

    public static class StatusRequest {
        public String status;
    }

    public static class DecisionRequest {
        public String decision;
    }
}
