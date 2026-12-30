package com.lac.chatbot.service;

import com.lac.chatbot.config.AppProperties;
import com.lac.chatbot.dto.AuthDtos.*;
import com.lac.chatbot.entity.Role;
import com.lac.chatbot.entity.User;
import com.lac.chatbot.exception.BadRequestException;
import com.lac.chatbot.exception.ForbiddenException;
import com.lac.chatbot.exception.ResourceNotFoundException;
import com.lac.chatbot.repository.RoleRepository;
import com.lac.chatbot.repository.UserRepository;
import com.lac.chatbot.security.JwtService;
import com.lac.chatbot.security.UserPrincipal;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final ActivityLogService activityLogService;
    private final AppProperties appProperties;

    public AuthService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            JwtService jwtService,
            ActivityLogService activityLogService,
            AppProperties appProperties
    ) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.activityLogService = activityLogService;
        this.appProperties = appProperties;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase();
        String reservedAdminEmail = appProperties.getAdmin().getEmail();
        if (reservedAdminEmail != null && !reservedAdminEmail.isBlank()
                && email.equalsIgnoreCase(reservedAdminEmail.trim())) {
            throw new ForbiddenException("This email address is reserved for system administration.");
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new BadRequestException("An account with this email already exists.");
        }

        Role userRole = roleRepository.findByName("ROLE_USER")
                .orElseThrow(() -> new ResourceNotFoundException("Default role ROLE_USER not initialized."));

        User user = new User();
        user.setFullName(request.fullName().trim());
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setPreferredLanguageCode(normalizeLang(request.preferredLanguageCode(), "en"));
        user.setSecondaryLanguageCode(normalizeOptionalLang(request.secondaryLanguageCode()));
        user.setEnabled(true);
        user.setContextMemoryEnabled(true);
        user.setRoles(Set.of(userRole));

        User saved = userRepository.save(user);
        UserPrincipal principal = new UserPrincipal(saved);
        String token = jwtService.generateToken(principal);

        activityLogService.log(saved.getId(), saved.getEmail(), "USER_REGISTER", "USER", saved.getId(),
                "Registered with preferred language " + saved.getPreferredLanguageCode(), "SUCCESS");

        return new AuthResponse(token, "Bearer", toSummary(saved));
    }

    public AuthResponse login(LoginRequest request) {
        String email = request.email().trim().toLowerCase();
        Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(email, request.password())
        );
        UserPrincipal principal = (UserPrincipal) auth.getPrincipal();
        User user = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));

        String token = jwtService.generateToken(principal);
        activityLogService.log(user.getId(), user.getEmail(), "USER_LOGIN", "USER", user.getId(),
                "Authenticated successfully", "SUCCESS");

        return new AuthResponse(token, "Bearer", toSummary(user));
    }

    public UserSummaryDto toSummary(User user) {
        return new UserSummaryDto(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getPreferredLanguageCode(),
                user.getSecondaryLanguageCode(),
                user.isEnabled(),
                user.isContextMemoryEnabledEffective(),
                user.getRoles().stream().map(Role::getName).sorted().toList(),
                user.getCreatedAt()
        );
    }

    private String normalizeLang(String code, String fallback) {
        if (code == null || code.isBlank()) return fallback;
        return code.trim().toLowerCase();
    }

    private String normalizeOptionalLang(String code) {
        if (code == null || code.isBlank()) return null;
        return code.trim().toLowerCase();
    }
}
