package com.lac.chatbot.repository;

import com.lac.chatbot.entity.SupportedLanguage;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface SupportedLanguageRepository extends JpaRepository<SupportedLanguage, Long> {
    Optional<SupportedLanguage> findByCodeIgnoreCase(String code);
    List<SupportedLanguage> findByActiveTrueOrderByIdAsc();
    List<SupportedLanguage> findAllByOrderByIdAsc();
}
