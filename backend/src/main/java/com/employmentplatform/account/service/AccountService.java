package com.employmentplatform.account.service;

import java.nio.charset.StandardCharsets;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

import com.employmentplatform.account.domain.AccountRole;
import com.employmentplatform.account.domain.UserAccount;
import com.employmentplatform.account.repository.UserAccountRepository;
import jakarta.validation.Validator;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AccountService {

    private final UserAccountRepository accounts;
    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwords;
    private final Validator validator;

    public AccountService(UserAccountRepository accounts, JdbcTemplate jdbc,
                          PasswordEncoder passwords, Validator validator) {
        this.accounts = accounts;
        this.jdbc = jdbc;
        this.passwords = passwords;
        this.validator = validator;
    }

    @Transactional
    public UserAccount createAdmin(String email, String password) {
        return createAccount(email, password, false);
    }

    @Transactional
    public void bootstrapFirstAdmin(String email, String password) {
        createAccount(email, password, true);
    }

    @Transactional
    public void disableAdmin(UUID id) {
        lockAccountWrites();
        UserAccount account = accounts.findById(id)
                .filter(candidate -> candidate.getRole() == AccountRole.ADMIN)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Admin account not found"));
        if (!account.isEnabled()) {
            return;
        }
        if (accounts.countByRoleAndEnabledTrue(AccountRole.ADMIN) <= 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The last enabled admin cannot be disabled");
        }
        account.disable();
    }

    @Transactional(readOnly = true)
    public List<UserAccount> listAdmins(Sort sort) {
        return accounts.findAllByRole(AccountRole.ADMIN, sort);
    }

    public static String normalizeEmail(String email) {
        return email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
    }

    private UserAccount createAccount(String email, String password, boolean bootstrap) {
        String normalizedEmail = normalizeEmail(email);
        if (!validator.validate(new AdminCredentials(normalizedEmail, password)).isEmpty()
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Provide a valid email and a password of at least 12 characters and at most 72 UTF-8 bytes");
        }
        lockAccountWrites();
        if (bootstrap && accounts.count() != 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An account already exists");
        }
        if (accounts.findByEmail(normalizedEmail).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with that email already exists");
        }
        return accounts.save(new UserAccount(normalizedEmail, passwords.encode(password), AccountRole.ADMIN));
    }

    private void lockAccountWrites() {
        // Serialize staff changes so concurrent disables cannot remove the last enabled admin.
        jdbc.execute("LOCK TABLE user_account IN SHARE ROW EXCLUSIVE MODE");
    }

    private record AdminCredentials(
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(min = 12) String password) {
    }
}
