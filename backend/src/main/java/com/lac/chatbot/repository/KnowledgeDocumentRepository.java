package com.lac.chatbot.repository;

import com.lac.chatbot.entity.KnowledgeDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface KnowledgeDocumentRepository extends JpaRepository<KnowledgeDocument, Long> {
    List<KnowledgeDocument> findAllByOrderByCreatedAtDesc();
    List<KnowledgeDocument> findByVerifiedTrueAndStatusOrderByCreatedAtDesc(KnowledgeDocument.DocumentStatus status);
    List<KnowledgeDocument> findByUploadedByIdOrderByCreatedAtDesc(Long userId);
    long countByVerifiedTrueAndStatus(KnowledgeDocument.DocumentStatus status);
    Optional<KnowledgeDocument> findByFileHash(String fileHash);
}
