package com.example.voie.repository;

import com.example.voie.entity.AccountHasRole;
import com.example.voie.entity.AccountRoleId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface AccountHasRoleRepository extends JpaRepository<AccountHasRole, AccountRoleId> {
}
