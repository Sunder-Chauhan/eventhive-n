package com.eventhive.eventhive.controller;

import com.eventhive.eventhive.service.RegistrationService;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/registrations")
@CrossOrigin(origins = "*")
public class RegistrationController {

    private final RegistrationService registrationService;

    public RegistrationController(RegistrationService registrationService) {
        this.registrationService = registrationService;
    }

    @GetMapping("/student/{studentId}")
    public ResponseEntity<?> getStudentRegistrations(@PathVariable Long studentId) {
        try {
            List<Map<String, Object>> registrations = registrationService.getStudentRegistrations(studentId);
            return ResponseEntity.ok(registrations);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @PostMapping
    public ResponseEntity<?> registerForEvent(@RequestBody RegistrationRequest request) {
        try {
            Map<String, Object> saved = registrationService.registerForEvent(
                    request.eventId,
                    request.studentId,
                    request.registrationType
            );
            return ResponseEntity.ok(saved);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @PatchMapping("/{registrationId}/type")
    public ResponseEntity<?> updateRegistrationType(
            @PathVariable Long registrationId,
            @RequestBody RegistrationTypeRequest request
    ) {
        try {
            Map<String, Object> updated = registrationService.updateRegistrationType(
                    registrationId,
                    request.studentId,
                    request.registrationType
            );
            return ResponseEntity.ok(updated);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @DeleteMapping("/{registrationId}")
    public ResponseEntity<?> cancelRegistration(
            @PathVariable Long registrationId,
            @RequestParam(required = false) Long studentId
    ) {
        try {
            Map<String, Object> cancelled = registrationService.cancelRegistration(registrationId, studentId);
            return ResponseEntity.ok(cancelled);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    public static class RegistrationRequest {
        public Long eventId;
        public Long studentId;
        public String registrationType;
    }

    public static class RegistrationTypeRequest {
        public Long studentId;
        public String registrationType;
    }
}
