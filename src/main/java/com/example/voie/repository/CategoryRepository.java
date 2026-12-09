package com.example.voie.repository;

import com.example.voie.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CategoryRepository extends JpaRepository<Category, String> {

    Optional<Category> findByCategoryCodeIgnoreCase(String categoryCode);

    List<Category> findAllByOrderByCategoryCodeAsc();
}
