package com.lac.chatbot.service;

import com.lac.chatbot.dto.AuthDtos.ChangePasswordRequest;
import com.lac.chatbot.dto.AuthDtos.UpdateProfileRequest;
import com.lac.chatbot.dto.AuthDtos.UserSummaryDto;
import com.lac.chatbot.entity.Role;
import com.lac.chatbot.entity.User;
import com.lac.chatbot.exception.BadRequestException;
import com.lac.chatbot.exception.ResourceNotFoundException;
import com.lac.chatbot.repository.RoleRepository;
import com.lac.chatbot.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthService authService;
    private final ActivityLogService activityLogService;

    public UserService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            PasswordEncoder passwordEncoder,
            AuthService authService,
            ActivityLogService activityLogService
    ) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.authService = authService;
        this.activityLogService = activityLogService;
    }

    public User getUserEntity(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with ID: " + id));
    }

    public UserSummaryDto getProfile(Long userId) {
        return authService.toSummary(getUserEntity(userId));
    }

    @Transactional
    public UserSummaryDto updateProfile(Long userId, UpdateProfileRequest request) {
        User user = getUserEntity(userId);
        user.setFullName(request.fullName().trim());
        user.setPreferredLanguageCode(request.preferredLanguageCode().trim().toLowerCase());
        user.setSecondaryLanguageCode(
                request.secondaryLanguageCode() == null || request.secondaryLanguageCode().isBlank()
                        ? null
                        : request.secondaryLanguageCode().trim().toLowerCase()
        );
        if (request.contextMemoryEnabled() != null) {
            user.setContextMemoryEnabled(request.contextMemoryEnabled());
        }
        User saved = userRepository.save(user);
        activityLogService.log(saved.getId(), saved.getEmail(), "PROFILE_UPDATE", "USER", saved.getId(),
                "Updated preferred language to " + saved.getPreferredLanguageCode(), "SUCCESS");
        return authService.toSummary(saved);
    }

    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest request) {
        User user = getUserEntity(userId);
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new BadRequestException("Current password is incorrect.");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
        activityLogService.log(user.getId(), user.getEmail(), "PASSWORD_CHANGE", "USER", user.getId(),
                "Password changed successfully", "SUCCESS");
    }

    public List<UserSummaryDto> getAllUsers() {
        return userRepository.findAll().stream()
                .map(authService::toSummary)
                .toList();
    }

    @Transactional
    public UserSummaryDto toggleUserEnabled(Long targetUserId, boolean enabled, Long adminId, String adminEmail) {
        if (targetUserId.equals(adminId) && !enabled) {
            throw new BadRequestException("You cannot disable your own active administrator account.");
        }
        User user = getUserEntity(targetUserId);
        user.setEnabled(enabled);
        User saved = userRepository.save(user);
        activityLogService.log(adminId, adminEmail, "ADMIN_USER_STATUS", "USER", saved.getId(),
                "Set user enabled=" + enabled, "SUCCESS");
        return authService.toSummary(saved);
    }

    @Transactional
    public UserSummaryDto updateUserRoles(Long targetUserId, List<String> roleNames, Long adminId, String adminEmail) {
        if (roleNames == null || roleNames.isEmpty()) {
            throw new BadRequestException("At least one role must be assigned.");
        }
        User user = getUserEntity(targetUserId);
        Set<Role> newRoles = new HashSet<>();
        for (String name : roleNames) {
            Role role = roleRepository.findByName(name.trim().toUpperCase())
                    .orElseThrow(() -> new BadRequestException("Unknown role: " + name));
            newRoles.add(role);
        }
        if (targetUserId.equals(adminId) && newRoles.stream().noneMatch(r -> "ROLE_ADMIN".equals(r.getName()))) {
            throw new BadRequestException("You cannot remove ROLE_ADMIN from your own account.");
        }
        user.setRoles(newRoles);
        User saved = userRepository.save(user);
        activityLogService.log(adminId, adminEmail, "ADMIN_USER_ROLES", "USER", saved.getId(),
                "Updated roles to " + roleNames, "SUCCESS");
        return authService.toSummary(saved);
    }
}
