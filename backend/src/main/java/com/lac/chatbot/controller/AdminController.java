package com.lac.chatbot.controller;

import com.lac.chatbot.dto.AdminDtos.*;
import com.lac.chatbot.dto.AuthDtos.UserSummaryDto;
import com.lac.chatbot.security.SecurityUtils;
import com.lac.chatbot.security.UserPrincipal;
import com.lac.chatbot.service.ActivityLogService;
import com.lac.chatbot.service.AdminDashboardService;
import com.lac.chatbot.service.SettingsService;
import com.lac.chatbot.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final AdminDashboardService dashboardService;
    private final UserService userService;
    private final ActivityLogService activityLogService;
    private final SettingsService settingsService;

    public AdminController(
            AdminDashboardService dashboardService,
            UserService userService,
            ActivityLogService activityLogService,
            SettingsService settingsService
    ) {
        this.dashboardService = dashboardService;
        this.userService = userService;
        this.activityLogService = activityLogService;
        this.settingsService = settingsService;
    }

    @GetMapping("/dashboard")
    public ResponseEntity<DashboardStatsDto> getDashboard() {
        return ResponseEntity.ok(dashboardService.getStats());
    }

    @GetMapping("/users")
    public ResponseEntity<List<UserSummaryDto>> getUsers() {
        return ResponseEntity.ok(userService.getAllUsers());
    }

    @PatchMapping("/users/{id}/status")
    public ResponseEntity<UserSummaryDto> updateUserStatus(
            @PathVariable Long id,
            @RequestBody Map<String, Boolean> body
    ) {
        UserPrincipal admin = SecurityUtils.requireCurrentUser();
        boolean enabled = Boolean.TRUE.equals(body.get("enabled"));
        return ResponseEntity.ok(userService.toggleUserEnabled(id, enabled, admin.getId(), admin.getEmail()));
    }

    @PutMapping("/users/{id}/roles")
    public ResponseEntity<UserSummaryDto> updateUserRoles(
            @PathVariable Long id,
            @RequestBody Map<String, List<String>> body
    ) {
        UserPrincipal admin = SecurityUtils.requireCurrentUser();
        return ResponseEntity.ok(userService.updateUserRoles(id, body.get("roles"), admin.getId(), admin.getEmail()));
    }

    @GetMapping("/logs")
    public ResponseEntity<List<ActivityLogDto>> getLogs() {
        return ResponseEntity.ok(activityLogService.getRecentLogs());
    }

    @GetMapping("/settings")
    public ResponseEntity<List<SettingDto>> getSettings() {
        return ResponseEntity.ok(settingsService.getAllSettings());
    }

    @PutMapping("/settings")
    public ResponseEntity<List<SettingDto>> updateSettings(@Valid @RequestBody UpdateSettingsRequest request) {
        UserPrincipal admin = SecurityUtils.requireCurrentUser();
        List<SettingDto> updated = settingsService.updateSettings(request.settings());
        activityLogService.log(admin.getId(), admin.getEmail(), "SETTINGS_UPDATE", "SETTINGS", null,
                "Updated keys: " + request.settings().keySet(), "SUCCESS");
        return ResponseEntity.ok(updated);
    }
}
