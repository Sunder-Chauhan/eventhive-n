package com.eventhive.eventhive.controller;

import com.eventhive.eventhive.entity.Admin;
import com.eventhive.eventhive.entity.User;
import com.eventhive.eventhive.service.AdminService;
import com.eventhive.eventhive.service.UserService;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;
    private final AdminService adminService;

    public UserController(UserService userService, AdminService adminService) {
        this.userService = userService;
        this.adminService = adminService;
    }

    // Register a new user
    @PostMapping("/register")
    public ResponseEntity<?> registerUser(@RequestBody User user) {

        try {
            Set<String> allowedRoles =
                    Set.of("STUDENT", "ORGANIZER");

            if (user.getRole() == null ||
                !allowedRoles.contains(user.getRole().toUpperCase())) {
                return ResponseEntity.badRequest()
                        .body(Map.of("message", "Invalid role"));
            }

            user.setRole(user.getRole().toUpperCase());

            User savedUser = userService.registerUser(user);

            return ResponseEntity.ok(Map.of(
                    "message", "Registration successful!",
                    "id", savedUser.getId(),
                    "fullName", savedUser.getFullName(),
                    "email", savedUser.getEmail(),
                    "role", savedUser.getRole()
            ));

        } catch (RuntimeException e) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", e.getMessage()));
        }
    }

    // Login an existing user or admin
    @PostMapping("/login")
    public ResponseEntity<?> loginUser(
            @RequestBody LoginRequest request) {

        try {
            Optional<Admin> adminMatch = adminService.authenticateAdmin(
                    request.email,
                    request.password
            );

            if (adminMatch.isPresent()) {
                Admin admin = adminMatch.get();
                return ResponseEntity.ok(Map.of(
                        "message", "Admin login successful!",
                        "id", admin.getId(),
                        "fullName", admin.getFullName(),
                        "email", admin.getEmail(),
                        "role", "ADMIN"
                ));
            }

            User user = userService.loginUser(
                    request.email,
                    request.password
            );

            if (Boolean.FALSE.equals(user.getActive())) {
                return ResponseEntity.status(403)
                        .body(Map.of("message", "Your account has been deactivated by an administrator."));
            }

            return ResponseEntity.ok(Map.of(
                    "message", "Login successful!",
                    "id", user.getId(),
                    "fullName", user.getFullName(),
                    "email", user.getEmail(),
                    "role", user.getRole()
            ));

        } catch (RuntimeException e) {
            return ResponseEntity.status(401)
                    .body(Map.of("message", "Invalid email or password"));
        }
    }

    // Get user profile
    @GetMapping("/{id}")
    public ResponseEntity<?> getUserProfile(@PathVariable Long id) {
        try {
            User user = userService.getUserById(id);
            return ResponseEntity.ok(toProfileMap(user, null));
        } catch (RuntimeException e) {
            return ResponseEntity.status(404)
                    .body(Map.of("message", e.getMessage()));
        }
    }

    // Update user profile
    @PutMapping("/{id}/profile")
    public ResponseEntity<?> updateUserProfile(
            @PathVariable Long id,
            @RequestBody ProfileUpdateRequest request
    ) {
        try {
            User updated = userService.updateProfile(
                    id,
                    request.fullName,
                    request.rollNumber,
                    request.department,
                    request.yearSemester,
                    request.contactNumber
            );
            return ResponseEntity.ok(toProfileMap(updated, "Profile updated successfully!"));
        } catch (DataIntegrityViolationException e) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "Roll number is already assigned to another account."));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", e.getMessage()));
        }
    }

    private Map<String, Object> toProfileMap(User user, String message) {
        Map<String, Object> map = new LinkedHashMap<>();
        if (message != null) {
            map.put("message", message);
        }
        map.put("id", user.getId());
        map.put("fullName", user.getFullName());
        map.put("email", user.getEmail());
        map.put("role", user.getRole());
        map.put("rollNumber", user.getRollNumber() != null ? user.getRollNumber() : "");
        map.put("department", user.getDepartment() != null ? user.getDepartment() : "");
        map.put("yearSemester", user.getYearSemester() != null ? user.getYearSemester() : "");
        map.put("contactNumber", user.getContactNumber() != null ? user.getContactNumber() : "");
        return map;
    }

    // Login request data
    public static class LoginRequest {
        public String email;
        public String password;
    }

    // Profile update request data
    public static class ProfileUpdateRequest {
        public String fullName;
        public String rollNumber;
        public String department;
        public String yearSemester;
        public String contactNumber;
    }
}
