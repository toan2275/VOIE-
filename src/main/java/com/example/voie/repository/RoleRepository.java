package com.example.voie.repository;

import com.example.voie.entity.Role;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RoleRepository extends JpaRepository<Role, String> {

    Optional<Role> findByName(String name);

    Optional<Role> findByCodeIgnoreCase(String code);

    List<Role> findAllByOrderByCodeAsc();

    Optional<Role> findByIsDefaultTrue();

    @Query(value = """
            SELECT r.name
            FROM roles r
            INNER JOIN account_roles ar ON r.id = ar.role_id
            INNER JOIN accounts a ON ar.account_id = a.id
            WHERE a.username = :username
            """, nativeQuery = true)
    List<String> findRoleNamesByUsername(@Param("username") String username);
}
