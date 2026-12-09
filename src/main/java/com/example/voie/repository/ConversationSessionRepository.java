package com.example.voie.repository;

import com.example.voie.entity.ConversationSession;
import com.example.voie.entity.enums.ConversationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ConversationSessionRepository extends JpaRepository<ConversationSession, String> {
    Page<ConversationSession> findByStatus(ConversationStatus status, Pageable pageable);
}
