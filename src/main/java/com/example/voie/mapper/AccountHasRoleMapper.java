package com.example.voie.mapper;

import com.example.voie.entity.Account;
import com.example.voie.entity.AccountHasRole;
import com.example.voie.entity.AccountRoleId;
import com.example.voie.entity.Role;

public final class AccountHasRoleMapper {

    private AccountHasRoleMapper() {
    }

    public static AccountHasRole toAccountHasRole(Account account, Role role) {
        return AccountHasRole.builder()
                .id(AccountRoleId.builder()
                        .accountId(account.getId())
                        .roleId(role.getId())
                        .build())
                .build();
    }
}
