package com.example.voie.repository;

import com.example.voie.entity.Permission;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Set;

@Repository
public interface PermissionRepository extends JpaRepository<Permission, String> {

    List<Permission> findAllByOrderByResourceAscCodeAsc();

    List<Permission> findByCodeIn(Collection<String> codes);

    @Query(value = """
            SELECT DISTINCT p.code
            FROM permissions p
            JOIN role_permissions rp ON p.id = rp.permission_id
            JOIN roles r ON r.id = rp.role_id
            JOIN account_roles ar ON ar.role_id = r.id
            WHERE ar.account_id = :userId
            """, nativeQuery = true)
    Set<String> getPermissionCodesByUserId(@Param("userId") String userId);
}
