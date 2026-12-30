package com.lac.chatbot.service;

import com.lac.chatbot.entity.User;
import com.lac.chatbot.entity.UserMemory;
import com.lac.chatbot.exception.BadRequestException;
import com.lac.chatbot.exception.ResourceNotFoundException;
import com.lac.chatbot.repository.UserMemoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Manages optional, user-controlled persistent memory across conversations.
 * Strictly isolated per user, and filters out sensitive secrets/IDs (passwords, Aadhaar, bank numbers, emails).
 */
@Service
public class UserMemoryService {

    public record UserMemoryDto(Long id, String key, String value, Instant updatedAt) {}

    private static final int MAX_MEMORIES_PER_USER = 12;
    private static final Pattern NAME_PATTERN = Pattern.compile(
            "(?i)(?:my name is|i am|i'm|call me)\\s+([A-Z][a-zA-Z]{1,24}(?:\\s+[A-Z][a-zA-Z]{1,24})?)");
    private static final Pattern PREP_GOAL_PATTERN = Pattern.compile(
            "(?i)(?:i am preparing for|preparing for|studying for|applying for)\\s+([^.!?\n]{3,65})");
    private static final Pattern ROLE_COURSE_PATTERN = Pattern.compile(
            "(?i)(?:i am a|i'm a|i work as a)\\s+([a-zA-Z0-9\\s-]{3,50}(?:student|developer|engineer|graduate|aspirant))");
    private static final Pattern REMEMBER_EXPLICIT = Pattern.compile(
            "(?i)^(?:please\\s+)?remember(?:\\s+that)?\\s+(.{4,180})$");
    private static final Pattern SENSITIVE_GUARD = Pattern.compile(
            "(?i)(password|passwd|secret|token|api[_-]?key|aadhaar|pan\\s+card|account\\s+number|cvv|otp|pin\\s*code|@)");

    private final UserMemoryRepository memoryRepository;
    private final UserService userService;

    public UserMemoryService(UserMemoryRepository memoryRepository, UserService userService) {
        this.memoryRepository = memoryRepository;
        this.userService = userService;
    }

    @Transactional(readOnly = true)
    public List<UserMemoryDto> listMemories(Long userId) {
        return memoryRepository.findByUserIdOrderByUpdatedAtDesc(userId).stream()
                .map(m -> new UserMemoryDto(m.getId(), m.getMemoryKey(), m.getMemoryValue(), m.getUpdatedAt()))
                .toList();
    }

    @Transactional
    public UserMemoryDto upsertMemory(Long userId, String rawKey, String rawValue) {
        if (rawKey == null || rawKey.isBlank() || rawValue == null || rawValue.isBlank()) {
            throw new BadRequestException("Memory key and value are required.");
        }
        String key = rawKey.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", "_");
        String val = rawValue.trim();
        if (SENSITIVE_GUARD.matcher(key + " " + val).find() || val.matches(".*\\b\\d{10,16}\\b.*")) {
            throw new BadRequestException("Sensitive personal numbers, passwords, or credentials cannot be stored in memory.");
        }
        User user = userService.getUserEntity(userId);
        List<UserMemory> existingList = memoryRepository.findByUserIdOrderByUpdatedAtDesc(userId);
        UserMemory memory = memoryRepository.findByUserIdAndMemoryKeyIgnoreCase(userId, key).orElse(null);
        if (memory == null) {
            if (existingList.size() >= MAX_MEMORIES_PER_USER) {
                // Evict oldest memory entry
                UserMemory oldest = existingList.get(existingList.size() - 1);
                memoryRepository.delete(oldest);
            }
            memory = new UserMemory();
            memory.setUser(user);
            memory.setMemoryKey(key.length() > 120 ? key.substring(0, 120) : key);
        }
        memory.setMemoryValue(val.length() > 450 ? val.substring(0, 450) : val);
        UserMemory saved = memoryRepository.save(memory);
        return new UserMemoryDto(saved.getId(), saved.getMemoryKey(), saved.getMemoryValue(), saved.getUpdatedAt());
    }

    @Transactional
    public UserMemoryDto updateMemoryById(Long id, Long userId, String rawKey, String rawValue) {
        UserMemory memory = memoryRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Memory entry not found."));
        String val = rawValue != null ? rawValue.trim() : "";
        if (val.isBlank()) throw new BadRequestException("Memory value cannot be empty.");
        if (SENSITIVE_GUARD.matcher((rawKey != null ? rawKey : "") + " " + val).find()
                || val.matches(".*\\b\\d{10,16}\\b.*")) {
            throw new BadRequestException("Sensitive personal numbers, passwords, or credentials cannot be stored in memory.");
        }
        if (rawKey != null && !rawKey.isBlank()) {
            memory.setMemoryKey(rawKey.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", "_"));
        }
        memory.setMemoryValue(val.length() > 450 ? val.substring(0, 450) : val);
        UserMemory saved = memoryRepository.save(memory);
        return new UserMemoryDto(saved.getId(), saved.getMemoryKey(), saved.getMemoryValue(), saved.getUpdatedAt());
    }

    @Transactional
    public void deleteMemory(Long id, Long userId) {
        UserMemory memory = memoryRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Memory entry not found."));
        memoryRepository.delete(memory);
    }

    @Transactional
    public void clearAllMemories(Long userId) {
        memoryRepository.deleteByUserId(userId);
    }

    @Transactional
    public void captureSafeFactsFromMessage(User user, String rawMessage) {
        if (user == null || !user.isContextMemoryEnabledEffective() || rawMessage == null || rawMessage.isBlank()) {
            return;
        }
        if (SENSITIVE_GUARD.matcher(rawMessage).find() || rawMessage.matches(".*\\b\\d{10,16}\\b.*")) {
            return;
        }
        Matcher nameM = NAME_PATTERN.matcher(rawMessage.trim());
        if (nameM.find()) {
            String candidate = nameM.group(1).trim();
            String lower = candidate.toLowerCase(Locale.ROOT);
            if (!lower.equals("fine") && !lower.equals("good") && !lower.equals("ready") && !lower.equals("sure")) {
                safeUpsertInternal(user, "preferred_name", candidate);
            }
        }
        Matcher prepM = PREP_GOAL_PATTERN.matcher(rawMessage.trim());
        if (prepM.find()) {
            safeUpsertInternal(user, "learning_goal", prepM.group(1).trim());
        }
        Matcher roleM = ROLE_COURSE_PATTERN.matcher(rawMessage.trim());
        if (roleM.find()) {
            safeUpsertInternal(user, "user_background", roleM.group(1).trim());
        }
        Matcher remM = REMEMBER_EXPLICIT.matcher(rawMessage.trim());
        if (remM.matches()) {
            safeUpsertInternal(user, "saved_preference", remM.group(1).trim());
        }
    }

    @Transactional(readOnly = true)
    public String buildMemoryPromptBlock(Long userId) {
        List<UserMemory> items = memoryRepository.findByUserIdOrderByUpdatedAtDesc(userId);
        if (items.isEmpty()) return "";
        StringBuilder sb = new StringBuilder("User Profile Memory:");
        int limit = Math.min(6, items.size());
        for (int i = 0; i < limit; i++) {
            UserMemory m = items.get(i);
            sb.append(" ").append(m.getMemoryKey()).append("=").append(m.getMemoryValue()).append(";");
        }
        return sb.toString();
    }

    private void safeUpsertInternal(User user, String key, String value) {
        if (value == null || value.isBlank() || SENSITIVE_GUARD.matcher(value).find()) return;
        UserMemory memory = memoryRepository.findByUserIdAndMemoryKeyIgnoreCase(user.getId(), key)
                .orElseGet(() -> {
                    UserMemory m = new UserMemory();
                    m.setUser(user);
                    m.setMemoryKey(key);
                    return m;
                });
        memory.setMemoryValue(value.length() > 250 ? value.substring(0, 250) : value);
        memoryRepository.save(memory);
    }
}
