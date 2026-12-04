package com.eventhive.eventhive.controller;

import com.eventhive.eventhive.service.OrganizerService;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/performances")
@CrossOrigin(origins = "*")
public class PerformanceController {

    private final OrganizerService organizerService;

    public PerformanceController(OrganizerService organizerService) {
        this.organizerService = organizerService;
    }

    @GetMapping("/event/{eventId}")
    public ResponseEntity<?> getEventPerformances(@PathVariable Long eventId) {
        return ResponseEntity.ok(organizerService.getPerformancesForEvent(eventId));
    }

    @GetMapping("/student/{studentId}")
    public ResponseEntity<?> getStudentRequests(@PathVariable Long studentId) {
        return ResponseEntity.ok(organizerService.getStudentPerformanceRequests(studentId));
    }

    @PostMapping("/request")
    public ResponseEntity<?> submitRequest(@RequestBody ParticipationRequestBody body) {
        try {
            return ResponseEntity.ok(organizerService.submitPerformanceRequest(
                    body.activityId,
                    body.studentId,
                    body.participationMode,
                    body.notes
            ));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @DeleteMapping("/request/{requestId}")
    public ResponseEntity<?> cancelRequest(
            @PathVariable Long requestId,
            @RequestParam(required = false) Long studentId
    ) {
        try {
            return ResponseEntity.ok(organizerService.cancelStudentPerformanceRequest(requestId, studentId));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    public static class ParticipationRequestBody {
        public Long activityId;
        public Long studentId;
        public String participationMode;
        public String notes;
    }
}
