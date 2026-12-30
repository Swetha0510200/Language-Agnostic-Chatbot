package com.lac.chatbot.repository;

import com.lac.chatbot.entity.Message;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;

public interface MessageRepository extends JpaRepository<Message, Long> {
    List<Message> findByConversationIdOrderByCreatedAtAsc(Long conversationId);

    long countByConversationId(Long conversationId);

    @Query("SELECT m.detectedLanguage, COUNT(m) FROM Message m WHERE m.senderType = 'USER' AND m.detectedLanguage IS NOT NULL GROUP BY m.detectedLanguage")
    List<Object[]> countMessagesByDetectedLanguage();

    long countBySenderType(Message.SenderType senderType);
}
