package com.employmentplatform.account.controller;

import java.util.List;
import java.util.UUID;

import com.employmentplatform.account.domain.UserAccount;
import com.employmentplatform.account.service.AccountService;
import com.employmentplatform.shared.AdminOrder;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/accounts")
public class AdminAccountResource {

    private final AccountService accounts;

    public AdminAccountResource(AccountService accounts) {
        this.accounts = accounts;
    }

    @GetMapping
    public List<AdminAccount> list(@RequestParam(defaultValue = "NEWEST") AdminOrder sort) {
        return accounts.listAdmins(sort.by("createdAt", "email")).stream().map(AdminAccount::from).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AdminAccount create(@RequestBody CreateAdmin request) {
        UserAccount account = accounts.createAdmin(request.email(), request.password());
        return AdminAccount.from(account);
    }

    @PostMapping("/{id}/disable")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void disable(@PathVariable UUID id) {
        accounts.disableAdmin(id);
    }

    public record CreateAdmin(String email, String password) {
    }

    public record AdminAccount(UUID id, String email, boolean enabled) {
        private static AdminAccount from(UserAccount account) {
            return new AdminAccount(account.getId(), account.getEmail(), account.isEnabled());
        }
    }
}
