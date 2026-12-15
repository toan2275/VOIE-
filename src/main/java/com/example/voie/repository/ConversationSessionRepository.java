package com.example.voie.repository;

import com.example.voie.entity.ConversationSession;
import com.example.voie.entity.enums.ConversationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ConversationSessionRepository extends JpaRepository<ConversationSession, String> {

    Optional<ConversationSession> findByExternalThreadId(String externalThreadId);

    Page<ConversationSession> findByStatus(ConversationStatus status, Pageable pageable);

    List<ConversationSession> findByLinkedDraftOrder_Id(String draftOrderId);

    @Query("""
            SELECT c
            FROM ConversationSession c
            WHERE (:status IS NULL OR c.status = :status)
              AND (:keyword IS NULL OR :keyword = ''
                   OR LOWER(c.customerName) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(COALESCE(c.lastMessagePreview, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(COALESCE(c.externalThreadId, '')) LIKE LOWER(CONCAT('%', :keyword, '%')))
            ORDER BY c.lastMessageAt DESC, c.createdAt DESC
            """)
    Page<ConversationSession> searchConversations(
            @Param("status") ConversationStatus status,
            @Param("keyword") String keyword,
            Pageable pageable
    );
}
