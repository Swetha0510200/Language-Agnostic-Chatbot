package com.lac.chatbot.repository;

import com.lac.chatbot.entity.Feedback;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
import java.util.Optional;

public interface FeedbackRepository extends JpaRepository<Feedback, Long> {
    @Query("SELECT f FROM Feedback f JOIN FETCH f.message m JOIN FETCH f.user u ORDER BY f.createdAt DESC")
    List<Feedback> findAllWithDetails();

    Optional<Feedback> findByMessageIdAndUserId(Long messageId, Long userId);
    long countByRating(Feedback.Rating rating);
    long countByReportedIncorrectTrue();
    long countByAdminStatus(Feedback.AdminStatus status);
}
