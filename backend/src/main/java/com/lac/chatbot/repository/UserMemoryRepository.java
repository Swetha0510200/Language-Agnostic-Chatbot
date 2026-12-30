package com.lac.chatbot.repository;

import com.lac.chatbot.entity.UserMemory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserMemoryRepository extends JpaRepository<UserMemory, Long> {
    List<UserMemory> findByUserIdOrderByUpdatedAtDesc(Long userId);
    Optional<UserMemory> findByUserIdAndMemoryKeyIgnoreCase(Long userId, String memoryKey);
    Optional<UserMemory> findByIdAndUserId(Long id, Long userId);
    void deleteByUserId(Long userId);
}
