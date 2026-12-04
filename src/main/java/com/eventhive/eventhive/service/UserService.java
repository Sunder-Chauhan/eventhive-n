package com.eventhive.eventhive.service;

import com.eventhive.eventhive.entity.Role;
import com.eventhive.eventhive.entity.User;
import com.eventhive.eventhive.repository.RoleRepository;
import com.eventhive.eventhive.repository.UserRepository;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final BCryptPasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository,
                       RoleRepository roleRepository) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = new BCryptPasswordEncoder();
    }

    // Register a new user
    public User registerUser(User user) {

        if (userRepository.existsByEmail(user.getEmail())) {
            throw new RuntimeException("Email is already registered!");
        }

        Role role = roleRepository.findByNameIgnoreCase(user.getRole())
                .orElseThrow(() -> new RuntimeException("Invalid role"));

        user.setRoleRef(role);
        user.setRole(role.getName());
        user.setActive(true);
        user.setPassword(passwordEncoder.encode(user.getPassword()));

        return userRepository.save(user);
    }

    // Login user
    public User loginUser(String email, String password) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                    new RuntimeException("User not found!"));

        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new RuntimeException("Invalid password!");
        }

        return user;
    }

    public User getUserById(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found!"));
    }

    public User updateProfile(Long id,
                              String fullName,
                              String rollNumber,
                              String department,
                              String yearSemester,
                              String contactNumber) {
        User user = getUserById(id);

        if (fullName != null && !fullName.trim().isEmpty()) {
            user.setFullName(fullName.trim());
        }

        user.setRollNumber(blankToNull(rollNumber));
        user.setDepartment(blankToNull(department));
        user.setYearSemester(blankToNull(yearSemester));
        user.setContactNumber(blankToNull(contactNumber));

        return userRepository.save(user);
    }

    private String blankToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
