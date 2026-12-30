package com.lac.chatbot.repository;

import com.lac.chatbot.entity.DocumentChunk;
import com.lac.chatbot.entity.KnowledgeDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface DocumentChunkRepository extends JpaRepository<DocumentChunk, Long> {
    List<DocumentChunk> findByDocumentIdOrderByChunkIndexAsc(Long documentId);

    @Query("SELECT c FROM DocumentChunk c JOIN FETCH c.document d WHERE d.status = :status AND (d.verified = true OR d.uploadedBy.id = :userId)")
    List<DocumentChunk> findSearchableChunksForUser(
            @Param("status") KnowledgeDocument.DocumentStatus status,
            @Param("userId") Long userId);

    @Query("SELECT c FROM DocumentChunk c JOIN FETCH c.document d WHERE d.status = :status AND d.verified = true")
    List<DocumentChunk> findAllVerifiedReadyChunks(@Param("status") KnowledgeDocument.DocumentStatus status);
}
