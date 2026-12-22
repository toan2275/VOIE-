package com.example.voie.repository;

import com.example.voie.entity.UserProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserProfileRepository extends JpaRepository<UserProfile, String> {

    Optional<UserProfile> findByAccountId(String accountId);

    Optional<UserProfile> findByEmailIgnoreCase(String email);

    boolean existsByEmail(String email);
}
