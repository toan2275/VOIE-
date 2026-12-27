package com.example.voie.repository;

import com.example.voie.entity.HitlFeedback;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface HitlFeedbackRepository extends JpaRepository<HitlFeedback, String> {

    @Query(value = """
            SELECT h
            FROM HitlFeedback h
            LEFT JOIN FETCH h.draftOrder o
            WHERE (:exportedOnly IS NULL OR h.exportedToDataset = :exportedOnly)
              AND (
                :keyword IS NULL
                OR LOWER(h.rawText) LIKE LOWER(CONCAT('%', :keyword, '%'))
                OR LOWER(COALESCE(h.correctedFields, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))
                OR LOWER(COALESCE(h.reviewedBy, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))
              )
            ORDER BY h.createdAt DESC
            """, countQuery = """
            SELECT COUNT(h)
            FROM HitlFeedback h
            WHERE (:exportedOnly IS NULL OR h.exportedToDataset = :exportedOnly)
              AND (
                :keyword IS NULL
                OR LOWER(h.rawText) LIKE LOWER(CONCAT('%', :keyword, '%'))
                OR LOWER(COALESCE(h.correctedFields, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))
                OR LOWER(COALESCE(h.reviewedBy, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))
              )
            """)
    Page<HitlFeedback> searchFeedbacks(
            @Param("exportedOnly") Boolean exportedOnly,
            @Param("keyword") String keyword,
            Pageable pageable);

    long countByExportedToDataset(boolean exportedToDataset);

    List<HitlFeedback> findByIdInOrderByCreatedAtAsc(List<String> ids);

    List<HitlFeedback> findByExportedToDatasetOrderByCreatedAtAsc(boolean exportedToDataset);

    List<HitlFeedback> findAllByOrderByCreatedAtAsc();
}
