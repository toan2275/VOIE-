package com.example.voie.repository;

import com.example.voie.entity.CatalogSize;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CatalogSizeRepository extends JpaRepository<CatalogSize, String> {

    List<CatalogSize> findAllByOrderByCodeAsc();
}
