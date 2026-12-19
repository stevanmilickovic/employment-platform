package com.employmentplatform.account.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.employmentplatform.account.domain.AccountRole;
import com.employmentplatform.account.domain.UserAccount;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Sort;

public interface UserAccountRepository extends JpaRepository<UserAccount, UUID> {

    Optional<UserAccount> findByEmail(String email);

    List<UserAccount> findAllByRole(AccountRole role, Sort sort);

    long countByRoleAndEnabledTrue(AccountRole role);
}
