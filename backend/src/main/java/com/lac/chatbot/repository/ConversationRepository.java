package com.lac.chatbot.repository;

import com.lac.chatbot.entity.Conversation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface ConversationRepository extends JpaRepository<Conversation, Long> {
    List<Conversation> findByUserIdAndArchivedFalseOrderByUpdatedAtDesc(Long userId);

    @Query("SELECT c FROM Conversation c WHERE c.user.id = :userId AND c.archived = false AND LOWER(c.title) LIKE LOWER(CONCAT('%', :q, '%')) ORDER BY c.updatedAt DESC")
    List<Conversation> searchByUserAndTitle(@Param("userId") Long userId, @Param("q") String query);

    Optional<Conversation> findByIdAndUserId(Long id, Long userId);
}
