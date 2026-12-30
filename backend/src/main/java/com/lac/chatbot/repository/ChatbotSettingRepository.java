package com.lac.chatbot.repository;

import com.lac.chatbot.entity.ChatbotSetting;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface ChatbotSettingRepository extends JpaRepository<ChatbotSetting, Long> {
    Optional<ChatbotSetting> findBySettingKey(String settingKey);
}
