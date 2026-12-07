package com.example.voie.repository;

import com.example.voie.entity.CatalogColor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CatalogColorRepository extends JpaRepository<CatalogColor, String> {

    Optional<CatalogColor> findByCodeIgnoreCase(String code);

    List<CatalogColor> findAllByOrderByCodeAsc();
}
