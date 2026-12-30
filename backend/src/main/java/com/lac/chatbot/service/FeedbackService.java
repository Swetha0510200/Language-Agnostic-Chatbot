package com.lac.chatbot.service;

import com.lac.chatbot.dto.AdminDtos.FeedbackCreateRequest;
import com.lac.chatbot.dto.AdminDtos.FeedbackDto;
import com.lac.chatbot.dto.AdminDtos.FeedbackUpdateRequest;
import com.lac.chatbot.entity.Feedback;
import com.lac.chatbot.entity.Message;
import com.lac.chatbot.entity.User;
import com.lac.chatbot.exception.BadRequestException;
import com.lac.chatbot.exception.ForbiddenException;
import com.lac.chatbot.exception.ResourceNotFoundException;
import com.lac.chatbot.repository.FeedbackRepository;
import com.lac.chatbot.repository.MessageRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class FeedbackService {

    private final FeedbackRepository feedbackRepository;
    private final MessageRepository messageRepository;
    private final UserService userService;
    private final ActivityLogService activityLogService;

    public FeedbackService(
            FeedbackRepository feedbackRepository,
            MessageRepository messageRepository,
            UserService userService,
            ActivityLogService activityLogService
    ) {
        this.feedbackRepository = feedbackRepository;
        this.messageRepository = messageRepository;
        this.userService = userService;
        this.activityLogService = activityLogService;
    }

    @Transactional
    public FeedbackDto submitFeedback(Long userId, FeedbackCreateRequest req) {
        Message message = messageRepository.findById(req.messageId())
                .orElseThrow(() -> new ResourceNotFoundException("Message not found: " + req.messageId()));
        if (!message.getConversation().getUser().getId().equals(userId)) {
            throw new ForbiddenException("You can only submit feedback on your own conversations.");
        }
        User user = userService.getUserEntity(userId);

        Feedback.Rating rating;
        try {
            rating = Feedback.Rating.valueOf(req.rating().trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Rating must be HELPFUL or NOT_HELPFUL.");
        }

        Feedback feedback = feedbackRepository.findByMessageIdAndUserId(message.getId(), userId)
                .orElseGet(Feedback::new);
        feedback.setMessage(message);
        feedback.setUser(user);
        feedback.setRating(rating);
        feedback.setReportedIncorrect(req.reportedIncorrect());
        feedback.setComment(req.comment() != null && !req.comment().isBlank() ? req.comment().trim() : null);
        if (feedback.getAdminStatus() == null) {
            feedback.setAdminStatus(Feedback.AdminStatus.OPEN);
        }

        Feedback saved = feedbackRepository.save(feedback);
        activityLogService.log(userId, user.getEmail(), "FEEDBACK_SUBMIT", "FEEDBACK", saved.getId(),
                "Rating=" + rating + ", reportedIncorrect=" + req.reportedIncorrect(), "SUCCESS");
        return toDto(saved);
    }

    public List<FeedbackDto> getAllFeedback() {
        return feedbackRepository.findAllWithDetails().stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public FeedbackDto reviewFeedback(Long feedbackId, FeedbackUpdateRequest req, Long adminId, String adminEmail) {
        Feedback feedback = feedbackRepository.findById(feedbackId)
                .orElseThrow(() -> new ResourceNotFoundException("Feedback not found: " + feedbackId));
        try {
            feedback.setAdminStatus(Feedback.AdminStatus.valueOf(req.adminStatus().trim().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Invalid status. Must be OPEN, REVIEWED, or RESOLVED.");
        }
        feedback.setAdminNotes(req.adminNotes() != null ? req.adminNotes().trim() : null);
        Feedback saved = feedbackRepository.save(feedback);
        activityLogService.log(adminId, adminEmail, "FEEDBACK_REVIEW", "FEEDBACK", saved.getId(),
                "Marked as " + saved.getAdminStatus(), "SUCCESS");
        return toDto(saved);
    }

    private FeedbackDto toDto(Feedback f) {
        Message msg = f.getMessage();
        List<Message> convMessages = messageRepository.findByConversationIdOrderByCreatedAtAsc(msg.getConversation().getId());
        String question = convMessages.stream()
                .filter(m -> m.getSenderType() == Message.SenderType.USER && !m.getCreatedAt().isAfter(msg.getCreatedAt()))
                .reduce((first, second) -> second)
                .map(Message::getOriginalText)
                .orElse("");

        return new FeedbackDto(
                f.getId(),
                msg.getId(),
                msg.getConversation().getId(),
                f.getUser().getEmail(),
                question,
                msg.getResponseText() != null ? msg.getResponseText() : msg.getOriginalText(),
                f.getRating().name(),
                f.isReportedIncorrect(),
                f.getComment(),
                f.getAdminStatus().name(),
                f.getAdminNotes(),
                f.getCreatedAt(),
                f.getUpdatedAt()
        );
    }
}
