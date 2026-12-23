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

    long countByStatusIn(List<ConversationStatus> statuses);

    List<ConversationSession> findByLinkedDraftOrder_Id(String draftOrderId);

    @Query(value = """
            SELECT c
            FROM ConversationSession c
            LEFT JOIN FETCH c.linkedDraftOrder d
            WHERE (:status IS NULL OR c.status = :status)
              AND (:activeOnly = false
                   OR c.status IN (com.example.voie.entity.enums.ConversationStatus.OPEN,
                                   com.example.voie.entity.enums.ConversationStatus.IN_PROGRESS)
                   OR c.unreadCount > 0)
              AND (:keyword IS NULL OR :keyword = ''
                   OR LOWER(c.customerName) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(COALESCE(c.lastMessagePreview, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(COALESCE(c.externalThreadId, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(COALESCE(d.orderCode, '')) LIKE LOWER(CONCAT('%', :keyword, '%')))
            ORDER BY c.lastMessageAt DESC, c.createdAt DESC
            """,
            countQuery = """
            SELECT COUNT(c)
            FROM ConversationSession c
            LEFT JOIN c.linkedDraftOrder d
            WHERE (:status IS NULL OR c.status = :status)
              AND (:activeOnly = false
                   OR c.status IN (com.example.voie.entity.enums.ConversationStatus.OPEN,
                                   com.example.voie.entity.enums.ConversationStatus.IN_PROGRESS)
                   OR c.unreadCount > 0)
              AND (:keyword IS NULL OR :keyword = ''
                   OR LOWER(c.customerName) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(COALESCE(c.lastMessagePreview, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(COALESCE(c.externalThreadId, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(COALESCE(d.orderCode, '')) LIKE LOWER(CONCAT('%', :keyword, '%')))
            """)
    Page<ConversationSession> searchConversations(
            @Param("status") ConversationStatus status,
            @Param("activeOnly") boolean activeOnly,
            @Param("keyword") String keyword,
            Pageable pageable
    );
}
