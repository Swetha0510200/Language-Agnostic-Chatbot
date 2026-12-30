package com.lac.chatbot.service;

import com.lac.chatbot.dto.AdminDtos.SupportCreateRequest;
import com.lac.chatbot.dto.AdminDtos.SupportRequestDto;
import com.lac.chatbot.dto.AdminDtos.SupportUpdateRequest;
import com.lac.chatbot.entity.Conversation;
import com.lac.chatbot.entity.Message;
import com.lac.chatbot.entity.SupportRequest;
import com.lac.chatbot.entity.User;
import com.lac.chatbot.exception.BadRequestException;
import com.lac.chatbot.exception.ForbiddenException;
import com.lac.chatbot.exception.ResourceNotFoundException;
import com.lac.chatbot.repository.ConversationRepository;
import com.lac.chatbot.repository.MessageRepository;
import com.lac.chatbot.repository.SupportRequestRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class SupportRequestService {

    private final SupportRequestRepository supportRepository;
    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;
    private final UserService userService;
    private final ActivityLogService activityLogService;

    public SupportRequestService(
            SupportRequestRepository supportRepository,
            ConversationRepository conversationRepository,
            MessageRepository messageRepository,
            UserService userService,
            ActivityLogService activityLogService
    ) {
        this.supportRepository = supportRepository;
        this.conversationRepository = conversationRepository;
        this.messageRepository = messageRepository;
        this.userService = userService;
        this.activityLogService = activityLogService;
    }

    @Transactional
    public SupportRequestDto createRequest(Long userId, SupportCreateRequest req) {
        User user = userService.getUserEntity(userId);
        SupportRequest ticket = new SupportRequest();
        ticket.setUser(user);
        ticket.setSubject(req.subject().trim());
        ticket.setDescription(req.description().trim());
        ticket.setPreferredLanguage(req.preferredLanguage() != null && !req.preferredLanguage().isBlank()
                ? req.preferredLanguage().trim().toLowerCase(Locale.ROOT)
                : user.getPreferredLanguageCode());

        if (req.conversationId() != null) {
            Conversation conv = conversationRepository.findByIdAndUserId(req.conversationId(), userId)
                    .orElseThrow(() -> new ForbiddenException("Conversation not found or not owned by you."));
            ticket.setConversation(conv);
        }
        if (req.messageId() != null) {
            Message msg = messageRepository.findById(req.messageId())
                    .orElseThrow(() -> new ResourceNotFoundException("Message not found."));
            if (!msg.getConversation().getUser().getId().equals(userId)) {
                throw new ForbiddenException("Message does not belong to your conversation.");
            }
            ticket.setMessage(msg);
        }

        SupportRequest saved = supportRepository.save(ticket);
        activityLogService.log(userId, user.getEmail(), "SUPPORT_TICKET_CREATE", "SUPPORT_REQUEST", saved.getId(),
                "Subject: " + saved.getSubject(), "SUCCESS");
        return toDto(saved);
    }

    public List<SupportRequestDto> getUserRequests(Long userId) {
        return supportRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(this::toDto)
                .toList();
    }

    public List<SupportRequestDto> getAllRequests() {
        return supportRepository.findAllWithUserOrderByCreatedAtDesc().stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public SupportRequestDto updateRequest(Long id, SupportUpdateRequest req, Long adminId, String adminEmail) {
        SupportRequest ticket = supportRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Support request not found: " + id));
        try {
            ticket.setStatus(SupportRequest.Status.valueOf(req.status().trim().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Invalid status. Must be OPEN, IN_PROGRESS, RESOLVED, or CLOSED.");
        }
        ticket.setAdminResponse(req.adminResponse() != null ? req.adminResponse().trim() : null);
        SupportRequest saved = supportRepository.save(ticket);
        activityLogService.log(adminId, adminEmail, "SUPPORT_TICKET_UPDATE", "SUPPORT_REQUEST", saved.getId(),
                "Updated ticket status to " + saved.getStatus(), "SUCCESS");
        return toDto(saved);
    }

    private SupportRequestDto toDto(SupportRequest s) {
        return new SupportRequestDto(
                s.getId(),
                s.getUser().getId(),
                s.getUser().getEmail(),
                s.getUser().getFullName(),
                s.getConversation() != null ? s.getConversation().getId() : null,
                s.getMessage() != null ? s.getMessage().getId() : null,
                s.getSubject(),
                s.getDescription(),
                s.getPreferredLanguage(),
                s.getStatus().name(),
                s.getAdminResponse(),
                s.getCreatedAt(),
                s.getUpdatedAt()
        );
    }
}
