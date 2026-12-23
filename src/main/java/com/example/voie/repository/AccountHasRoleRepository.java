package com.example.voie.repository;

import com.example.voie.entity.AccountHasRole;
import com.example.voie.entity.AccountRoleId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AccountHasRoleRepository extends JpaRepository<AccountHasRole, AccountRoleId> {
    List<AccountHasRole> findById_AccountId(String accountId);

    List<AccountHasRole> findById_RoleId(String roleId);

    void deleteById_AccountId(String accountId);
}
