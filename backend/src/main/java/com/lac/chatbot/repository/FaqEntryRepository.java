package com.lac.chatbot.repository;

import com.lac.chatbot.entity.FaqEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface FaqEntryRepository extends JpaRepository<FaqEntry, Long> {
    List<FaqEntry> findByActiveTrueAndVerifiedTrueOrderByUpdatedAtDesc();
    List<FaqEntry> findAllByOrderByUpdatedAtDesc();
}
