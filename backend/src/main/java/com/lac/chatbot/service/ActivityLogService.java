package com.lac.chatbot.service;

import com.lac.chatbot.dto.AdminDtos.ActivityLogDto;
import com.lac.chatbot.entity.ActivityLog;
import com.lac.chatbot.repository.ActivityLogRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.List;

@Service
public class ActivityLogService {

    private final ActivityLogRepository activityLogRepository;

    public ActivityLogService(ActivityLogRepository activityLogRepository) {
        this.activityLogRepository = activityLogRepository;
    }

    public void log(Long userId, String userEmail, String action, String entityType, Long entityId, String details, String status) {
        ActivityLog entry = new ActivityLog();
        entry.setUserId(userId);
        entry.setUserEmail(userEmail);
        entry.setAction(action);
        entry.setEntityType(entityType);
        entry.setEntityId(entityId);
        entry.setDetails(details != null && details.length() > 1000 ? details.substring(0, 1000) : details);
        entry.setStatus(status != null ? status : "SUCCESS");
        entry.setIpAddress(resolveClientIp());
        activityLogRepository.save(entry);
    }

    public List<ActivityLogDto> getRecentLogs() {
        return activityLogRepository.findTop200ByOrderByCreatedAtDesc().stream()
                .map(this::toDto)
                .toList();
    }

    public ActivityLogDto toDto(ActivityLog log) {
        return new ActivityLogDto(
                log.getId(),
                log.getUserId(),
                log.getUserEmail(),
                log.getAction(),
                log.getEntityType(),
                log.getEntityId(),
                log.getDetails(),
                log.getIpAddress(),
                log.getStatus(),
                log.getCreatedAt()
        );
    }

    private String resolveClientIp() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            HttpServletRequest req = attrs.getRequest();
            String forwarded = req.getHeader("X-Forwarded-For");
            if (forwarded != null && !forwarded.isBlank()) {
                return forwarded.split(",")[0].trim();
            }
            return req.getRemoteAddr();
        }
        return "system";
    }
}
