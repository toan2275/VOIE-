package com.example.voie.repository;

import com.example.voie.entity.HitlFeedback;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HitlFeedbackRepository extends JpaRepository<HitlFeedback, String> {
    Page<HitlFeedback> findByExportedToDataset(Boolean exportedToDataset, Pageable pageable);
}
