package com.lac.chatbot.repository;

import com.lac.chatbot.entity.SupportRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;

public interface SupportRequestRepository extends JpaRepository<SupportRequest, Long> {
    List<SupportRequest> findByUserIdOrderByCreatedAtDesc(Long userId);

    @Query("SELECT s FROM SupportRequest s JOIN FETCH s.user u ORDER BY s.createdAt DESC")
    List<SupportRequest> findAllWithUserOrderByCreatedAtDesc();

    long countByStatus(SupportRequest.Status status);
}
